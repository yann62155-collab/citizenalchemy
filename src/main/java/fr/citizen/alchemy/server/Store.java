package fr.citizen.alchemy.server;

import fr.citizen.alchemy.CitizenAlchemy;
import fr.citizen.alchemy.block.StationBlockEntity;
import fr.citizen.alchemy.core.Catalog;
import fr.citizen.alchemy.core.Contracts;
import fr.citizen.alchemy.core.PlayerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Sauvegarde dans le monde (data/citizenalchemy.dat), en même temps que lui : progression et commandes. */
public final class Store extends SavedData {
    private static final class Contenu {
        Map<String, PlayerData> joueurs = new LinkedHashMap<>();
        Contracts contrats = new Contracts();
        long evenementFin;
        List<Rappel> rappels = new ArrayList<>();
    }

    /** Préparation longue dont le joueur doit être prévenu, même s'il revient plus tard. */
    static final class Rappel {
        String joueur = "", nom = "", dimension = "";
        int x, y, z;
        long fin;
    }

    private Contenu c = new Contenu();

    public static Store de(MinecraftServer serveur) {
        return serveur.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Store::new, Store::charger), "citizenalchemy");
    }

    public static PlayerData joueur(ServerPlayer p) {
        PlayerData d = de(p.server).joueur(p.getStringUUID());
        d.nom = p.getGameProfile().getName();
        return d;
    }

    /** Toute lecture peut être suivie d'une modification : on marque la sauvegarde à écrire. */
    public PlayerData joueur(String uuid) {
        setDirty();
        return c.joueurs.computeIfAbsent(uuid, k -> new PlayerData());
    }

    public Contracts contrats() {
        setDirty();
        return c.contrats;
    }

    void rappeler(String joueur, String nom, BlockPos pos, String dimension, long fin) {
        Rappel r = new Rappel();
        r.joueur = joueur;
        r.nom = nom;
        r.dimension = dimension;
        r.x = pos.getX();
        r.y = pos.getY();
        r.z = pos.getZ();
        r.fin = fin;
        c.rappels.add(r);
        setDirty();
    }

    /** Prévient les joueurs connectés ; les autres le seront à leur retour. */
    void rappels(MinecraftServer serveur) {
        long t = serveur.overworld().getGameTime();
        for (Iterator<Rappel> it = c.rappels.iterator(); it.hasNext(); ) {
            Rappel r = it.next();
            ServerPlayer p = r.fin > t ? null : serveur.getPlayerList().getPlayer(UUID.fromString(r.joueur));
            if (p == null) continue;
            it.remove();
            setDirty();
            BlockPos pos = new BlockPos(r.x, r.y, r.z);
            boolean ici = p.level().dimension().location().toString().equals(r.dimension);
            // déjà récupérée ou bloc retiré : inutile de déranger
            if (ici && p.level().isLoaded(pos) && !(p.level().getBlockEntity(pos) instanceof StationBlockEntity s && s.job() != null && s.job().fin == r.fin)) continue;
            Service.dire(p, r.nom + " : c'est prêt, à récupérer en " + r.x + ", " + r.y + ", " + r.z + ".");
        }
    }

    public boolean evenement() { return System.currentTimeMillis() < c.evenementFin; }

    public void evenement(int minutes) {
        c.evenementFin = System.currentTimeMillis() + minutes * 60_000L;
        setDirty();
    }

    /** Pour les tests : relit une sauvegarde sans toucher à celle du monde. */
    public static Store relire(CompoundTag tag, HolderLookup.Provider registries) { return charger(tag, registries); }

    /** Une sauvegarde illisible est mise de côté avant de repartir de zéro, pour ne jamais perdre les données d'origine. */
    private static Store charger(CompoundTag tag, HolderLookup.Provider registries) {
        Store s = new Store();
        byte[] octets = tag.getByteArray("json");
        if (octets.length == 0) return s;
        try {
            s.c = Catalog.COMPACT.fromJson(new String(octets, StandardCharsets.UTF_8), Contenu.class);
        } catch (RuntimeException e) {
            CitizenAlchemy.LOGGER.error("Sauvegarde illisible, copiée dans {}", Config.mettreDeCote(octets), e);
        }
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putByteArray("json", Catalog.COMPACT.toJson(c).getBytes(StandardCharsets.UTF_8));
        return tag;
    }
}
