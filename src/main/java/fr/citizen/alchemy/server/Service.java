package fr.citizen.alchemy.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.citizen.alchemy.CitizenAlchemy;
import fr.citizen.alchemy.Registre;
import fr.citizen.alchemy.api.Ecus;
import fr.citizen.alchemy.api.FournisseurEcus;
import fr.citizen.alchemy.block.StationBlock;
import fr.citizen.alchemy.block.StationBlockEntity;
import fr.citizen.alchemy.core.Catalog;
import fr.citizen.alchemy.core.Contracts;
import fr.citizen.alchemy.core.Contracts.Contrat;
import fr.citizen.alchemy.core.Contracts.Fiole;
import fr.citizen.alchemy.core.Job;
import fr.citizen.alchemy.core.PlayerData;
import fr.citizen.alchemy.core.Quality;
import fr.citizen.alchemy.core.Recipe;
import fr.citizen.alchemy.core.Rules;
import fr.citizen.alchemy.core.Settings;
import fr.citizen.alchemy.core.Texte;
import fr.citizen.alchemy.item.Donnees;
import fr.citizen.alchemy.item.IngredientItem;
import fr.citizen.alchemy.net.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Toutes les actions des joueurs. Tout est vérifié et exécuté ici, sur le thread du serveur : le client n'envoie que des
 * intentions (« fabriquer cette recette »), jamais un résultat.
 */
public final class Service {
    /** Réponse affichée au joueur. */
    public record Reponse(boolean ok, String message) {
        static Reponse non(String m) { return new Reponse(false, m); }
        static Reponse oui(String m) { return new Reponse(true, m); }
    }

    private static final Random ALEA = new Random();
    private static final Map<UUID, long[]> DEBIT = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> EXPERIENCE = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> PRESENCE = new ConcurrentHashMap<>();
    private static final List<String> ESSENCES = List.of("essence_vitale", "essence_ardente", "essence_lunaire", "essence_d_ombre");

    private Service() {}

    static void oublier(UUID id) {
        DEBIT.remove(id);
        EXPERIENCE.remove(id);
        PRESENCE.remove(id);
    }

    // ---------------------------------------------------------------- réseau

    /** Au plus 10 demandes par seconde et par joueur. */
    private static boolean tropVite(ServerPlayer joueur) {
        long s = System.currentTimeMillis() / 1000;
        long[] d = DEBIT.computeIfAbsent(joueur.getUUID(), k -> new long[2]);
        if (d[0] != s) {
            d[0] = s;
            d[1] = 0;
        }
        return ++d[1] > 10;
    }

    public static void recevoir(ServerPlayer joueur, String action, String args) {
        if (tropVite(joueur) || !joueur.isAlive() || joueur.isSpectator()) return;
        JsonObject a;
        try {
            JsonElement e = JsonParser.parseString(args);
            if (!e.isJsonObject()) return;
            a = e.getAsJsonObject();
        } catch (RuntimeException mauvais) {
            return;
        }
        Reponse r;
        try {
            r = executer(joueur, action, a);
        } catch (IllegalArgumentException | IllegalStateException | ClassCastException | NullPointerException | UnsupportedOperationException mauvais) {
            CitizenAlchemy.LOGGER.warn("Demande invalide de {} ({}) : {}", joueur.getGameProfile().getName(), action, mauvais.toString());
            r = Reponse.non("Demande invalide.");
        }
        Net.envoyer(joueur, Vues.construire(joueur, r, null));
    }

    public static void ouvrir(ServerPlayer joueur, String onglet) {
        boolean pot = JobCheck.potionniste(joueur);
        if (!pot && !onglet.equals("contrats")) {
            JobCheck.exiger(joueur);
            return;
        }
        Net.envoyer(joueur, Vues.construire(joueur, null, onglet));
    }

    public static Reponse executer(ServerPlayer joueur, String action, JsonObject a) {
        // accessibles à tous : commander et récupérer son dû
        switch (action) {
            case "voir" -> {
                presence(joueur);
                return null;
            }
            case "contrat_creer" -> {
                return creerContrat(joueur, a.get("recette").getAsString(), a.get("quantite").getAsInt(), a.get("qualite").getAsInt(),
                        a.get("recompense").getAsLong(), a.get("jours").getAsInt());
            }
            case "contrat_annuler" -> {
                String e = contrats(joueur).annuler(a.get("id").getAsInt(), joueur.getStringUUID(), false);
                return e != null ? Reponse.non(e) : Reponse.oui("Commande annulée. Tes écus t'attendent dans « À retirer ».");
            }
            case "boite" -> { return viderBoite(joueur); }
            default -> { }
        }
        if (!JobCheck.exiger(joueur)) return Reponse.non("Réservé aux entreprises de potionniste.");
        presence(joueur);
        return switch (action) {
            case "fabriquer" -> fabriquer(joueur, a.get("id").getAsString(), a.get("variante").getAsString(), a.get("lot").getAsInt(), a.get("meilleurs").getAsBoolean());
            case "recuperer" -> recuperer(joueur, new BlockPos(a.get("x").getAsInt(), a.get("y").getAsInt(), a.get("z").getAsInt()));
            case "experimenter" -> experimenter(joueur, liste(a.getAsJsonArray("items")));
            case "etudier" -> etudier(joueur, a.get("id").getAsString(), a.get("variante").getAsString());
            case "contrat_accepter" -> {
                Contrat c = contrats(joueur).trouver(a.get("id").getAsInt());
                Reponse off = contratsFermes();
                if (off != null) yield off;
                if (c != null && !connait(joueur, c.recette)) yield Reponse.non("Tu ne connais pas encore cette recette.");
                String e = contrats(joueur).accepter(Config.reglages(), a.get("id").getAsInt(), joueur.getStringUUID(), nom(joueur));
                if (e == null && c != null) prevenir(joueur.server, c.client, nom(joueur) + " prépare ta commande n° " + c.id + ".");
                yield e != null ? Reponse.non(e) : Reponse.oui("Commande acceptée. Livre-la avant la date limite.");
            }
            case "contrat_livrer" -> livrer(joueur, a.get("id").getAsInt());
            case "contrat_abandonner" -> {
                String e = contrats(joueur).abandonner(a.get("id").getAsInt(), joueur.getStringUUID());
                yield e != null ? Reponse.non(e) : Reponse.oui("Commande remise au tableau. Tes fioles t'attendent dans « À retirer ».");
            }
            default -> Reponse.non("Action inconnue.");
        };
    }

    private static Set<String> liste(JsonArray l) {
        Set<String> out = new LinkedHashSet<>();
        for (JsonElement e : l) out.add(Texte.id(e.getAsString()));
        return out;
    }

    static String nom(ServerPlayer p) { return p.getGameProfile().getName(); }
    static Contracts contrats(ServerPlayer p) { return Store.de(p.server).contrats(); }

    private static boolean connait(ServerPlayer p, String recette) {
        Recipe r = Config.catalogue().recette(recette);
        return r != null && Store.joueur(p).connait(r);
    }

    /** L'interface demande une mise à jour toutes les quelques secondes : c'est ce temps qui est compté. */
    private static void presence(ServerPlayer p) {
        long now = System.currentTimeMillis();
        Long avant = PRESENCE.put(p.getUUID(), now);
        if (avant != null && now - avant < 30_000 && JobCheck.potionniste(p)) Store.joueur(p).compter("temps_ms", now - avant);
    }

    static void prevenir(MinecraftServer serveur, String uuid, String message) {
        if (uuid.isEmpty()) return;
        ServerPlayer p = serveur.getPlayerList().getPlayer(UUID.fromString(uuid));
        if (p != null) dire(p, message);
    }

    static void dire(ServerPlayer p, String message) {
        p.sendSystemMessage(Component.literal("⚗ ").withStyle(ChatFormatting.GOLD).append(Component.literal(message).withStyle(ChatFormatting.YELLOW)));
    }

    // ---------------------------------------------------------------- inventaire

    static Map<String, Integer> inventaire(ServerPlayer p) {
        Map<String, Integer> m = new HashMap<>();
        for (ItemStack s : p.getInventory().items) if (!s.isEmpty()) m.merge(Donnees.idDe(s), s.getCount(), Integer::sum);
        return m;
    }

    /** Retire un coût déjà vérifié. @return pureté moyenne des ingrédients utilisés, de 0 à 1 */
    private static double consommer(ServerPlayer p, Map<String, Integer> cout, boolean meilleurs) {
        int somme = 0, total = 0;
        Comparator<ItemStack> ordre = Comparator.comparingInt(Donnees::purete);
        if (meilleurs) ordre = ordre.reversed();
        for (Map.Entry<String, Integer> e : cout.entrySet()) {
            List<ItemStack> piles = new ArrayList<>();
            for (ItemStack s : p.getInventory().items) if (!s.isEmpty() && Donnees.idDe(s).equals(e.getKey())) piles.add(s);
            piles.sort(ordre);
            int reste = e.getValue();
            for (ItemStack s : piles) {
                int n = Math.min(reste, s.getCount());
                if (s.getItem() instanceof IngredientItem) {
                    somme += n * Donnees.purete(s);
                    total += n;
                }
                s.shrink(n);
                reste -= n;
                if (reste == 0) break;
            }
            if (reste > 0) throw new IllegalStateException("ingrédient manquant : " + e.getKey());
        }
        p.getInventory().setChanged();
        p.containerMenu.broadcastChanges();
        return total == 0 ? 0 : somme / (2.0 * total);
    }

    /** Donne des objets, au sol si l'inventaire est plein. */
    public static void donner(ServerPlayer p, ItemStack modele, long nombre) {
        while (nombre > 0 && !modele.isEmpty()) {
            ItemStack s = modele.copyWithCount((int) Math.min(nombre, modele.getMaxStackSize()));
            nombre -= s.getCount();
            if (!p.getInventory().add(s) && !s.isEmpty()) p.drop(s, false);
        }
        p.containerMenu.broadcastChanges();
    }

    // ---------------------------------------------------------------- laboratoire

    /** Équipements chargés autour du joueur, du plus proche au plus lointain. */
    static List<StationBlockEntity> laboratoire(ServerPlayer p) {
        int portee = Config.reglages().porteeLaboratoire;
        ServerLevel level = p.serverLevel();
        BlockPos ici = p.blockPosition();
        List<StationBlockEntity> out = new ArrayList<>();
        for (int cx = (ici.getX() - portee) >> 4; cx <= (ici.getX() + portee) >> 4; cx++) {
            for (int cz = (ici.getZ() - portee) >> 4; cz <= (ici.getZ() + portee) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values())
                    if (be instanceof StationBlockEntity s && !s.isRemoved() && s.getBlockPos().closerThan(ici, portee)) out.add(s);
            }
        }
        out.sort(Comparator.comparingDouble(s -> s.getBlockPos().distSqr(ici)));
        return out;
    }

    /** Meilleur équipement libre de ce type ; null s'il n'y en a pas. */
    static StationBlockEntity libre(List<StationBlockEntity> labo, Recipe r) {
        StationBlockEntity mieux = null;
        for (StationBlockEntity s : labo)
            if (s.job() == null && s.type().equals(r.station) && s.niveau() >= r.niveauStation && (mieux == null || s.niveau() > mieux.niveau())) mieux = s;
        return mieux;
    }

    public static boolean estKit(ItemStack s) { return s.is(Registre.KIT_2.get()) || s.is(Registre.KIT_3.get()); }

    public static void ameliorer(ServerPlayer p, BlockPos pos, ItemStack kit) {
        if (!JobCheck.exiger(p)) return;
        BlockState state = p.level().getBlockState(pos);
        if (!state.hasProperty(StationBlock.NIVEAU)) return;
        int voulu = kit.is(Registre.KIT_3.get()) ? 3 : 2;
        int niveau = state.getValue(StationBlock.NIVEAU);
        int rang = voulu == 3 ? 5 : 3;
        if (niveau >= voulu) dire(p, "Cet équipement est déjà au niveau " + niveau + ".");
        else if (niveau != voulu - 1) dire(p, "Il faut d'abord l'élever au niveau " + (voulu - 1) + ".");
        else if (Config.reglages().rangPour(Store.joueur(p).xp) < rang) dire(p, "Il faut être " + Config.reglages().rang(rang).nom + ".");
        else {
            p.level().setBlock(pos, state.setValue(StationBlock.NIVEAU, voulu), Block.UPDATE_ALL);
            kit.consume(1, p);
            p.level().playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1, 1);
            dire(p, "Équipement amélioré au niveau " + voulu + ".");
        }
    }

    /** Clic droit : récupère une fabrication terminée, sinon ouvre l'interface. */
    public static void utiliserStation(ServerPlayer p, BlockPos pos) {
        if (!JobCheck.exiger(p) || !(p.level().getBlockEntity(pos) instanceof StationBlockEntity s)) return;
        if (s.job() != null && s.job().pret(p.level().getGameTime()) && s.job().joueur.equals(p.getStringUUID())) {
            dire(p, recuperer(p, pos).message());
            return;
        }
        ouvrir(p, s.type().equals("table_recherche") ? "recherche" : s.job() != null ? "laboratoire" : "fabrication");
    }

    // ---------------------------------------------------------------- fabrication

    public static Reponse fabriquer(ServerPlayer p, String id, String variante, int lot, boolean meilleurs) {
        Catalog c = Config.catalogue();
        Settings s = c.reglages;
        PlayerData d = Store.joueur(p);
        Recipe r = c.recette(id);
        if (r == null || !d.connait(r)) return Reponse.non("Tu ne connais pas cette recette.");
        int rang = s.rangPour(d.xp);
        if (rang < r.rang) return Reponse.non("Il faut être " + s.rang(r.rang).nom + ".");
        if (lot < 1 || lot > s.rang(rang).lot) return Reponse.non("Lot de " + s.rang(rang).lot + " au plus à ton rang.");
        if (!variante.isEmpty() && (!r.potion() || !d.savoir(r.id).variantes.contains(variante))) return Reponse.non("Tu n'as pas encore étudié cette variante.");
        if (r.potion() ? false : Donnees.objet(r.resultat) == null) return Reponse.non("Cette recette produit un objet qui n'existe pas : préviens un admin.");
        StationBlockEntity station = libre(laboratoire(p), r);
        if (station == null) return Reponse.non("Aucun équipement libre à proximité : " + Catalog.STATIONS.get(r.station)
                + (r.niveauStation > 1 ? " de niveau " + r.niveauStation : "") + ".");
        Map<String, Integer> cout = Rules.cout(s, r, variante, lot);
        if (!Rules.suffisant(cout, inventaire(p))) return Reponse.non("Il te manque des ingrédients.");

        double purete = consommer(p, cout, meilleurs);
        Job j = new Job();
        j.joueur = p.getStringUUID();
        j.joueurNom = nom(p);
        j.recette = r.id;
        j.variante = variante;
        j.lot = lot;
        j.consomme = new LinkedHashMap<>(cout);
        Integer eau = j.consomme.remove("minecraft:water_bucket");
        if (eau != null) donner(p, new ItemStack(Items.BUCKET), eau);
        int score = Rules.score(s, rang, station.niveau(), Rules.maitrise(s, d.fabrications(r.id)), purete) + Rules.bonusFacilite(c, r);
        j.qualite = Rules.tirer(s, score, ALEA).ordinal();
        j.debut = p.level().getGameTime();
        int secondes = Rules.secondes(s, r, station.niveau(), lot);
        j.fin = j.debut + secondes * 20L;
        station.definirJob(j);
        p.level().playSound(null, station.getBlockPos(), SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1, 1);
        if (secondes >= 60) Store.de(p.server).rappeler(p.getStringUUID(), r.nom, station.getBlockPos(), p.level().dimension().location().toString(), j.fin);
        return Reponse.oui(r.nom + " : prêt dans " + Texte.duree(secondes) + "." + (secondes >= 60 ? " Tu peux t'éloigner, tu seras prévenu." : ""));
    }

    /** Objets issus d'une fabrication terminée. */
    public static List<ItemStack> produits(Job j) {
        Catalog c = Config.catalogue();
        Recipe r = c.recetteBrute(j.recette);
        if (r == null) return List.of();
        ItemStack modele;
        int n;
        if (r.potion()) {
            modele = Donnees.creer(c, new Fiole(r.id, j.qualite, j.variante, j.joueurNom, 1), 1);
            n = j.lot;
        } else {
            // une préparation soignée donne un ingrédient plus pur
            modele = Donnees.ingredient(r.resultat, 1, Math.max(0, j.qualite - 1));
            n = j.lot * r.nombre;
        }
        List<ItemStack> out = new ArrayList<>();
        while (n > 0 && !modele.isEmpty()) {
            ItemStack s = modele.copyWithCount(Math.min(n, modele.getMaxStackSize()));
            n -= s.getCount();
            out.add(s);
        }
        return out;
    }

    public static Reponse recuperer(ServerPlayer p, BlockPos pos) {
        if (!pos.closerThan(p.blockPosition(), Config.reglages().porteeLaboratoire + 1) || !p.level().isLoaded(pos)
                || !(p.level().getBlockEntity(pos) instanceof StationBlockEntity station)) return Reponse.non("Approche-toi de l'équipement.");
        Job j = station.job();
        if (j == null) return Reponse.non("Rien à récupérer ici.");
        if (!j.joueur.equals(p.getStringUUID())) return Reponse.non("Cette fabrication appartient à " + j.joueurNom + ".");
        if (!j.pret(p.level().getGameTime())) return Reponse.non("Ce n'est pas encore prêt.");
        Settings s = Config.reglages();
        Recipe r = Config.catalogue().recetteBrute(j.recette);
        if (r == null) return Reponse.non("Cette recette n'existe plus : préviens un admin.");
        List<ItemStack> produits = produits(j);
        station.definirJob(null); // vidé avant de donner : aucune double récupération possible
        for (ItemStack st : produits) donner(p, st, st.getCount());

        PlayerData d = Store.joueur(p);
        PlayerData.Savoir k = d.savoir(r.id);
        int avant = Rules.maitrise(s, k.fabrications);
        k.fabrications += j.lot;
        int gain = Rules.xpFabrication(s, d, r, j.lot, jour());
        int m = Rules.maitrise(s, k.fabrications);
        if (r.potion()) {
            gain += (m - avant) * s.xpMaitrise;
            d.compter("potions", j.lot);
            if (j.qualite == 3) d.compter("legendaires", j.lot);
        }
        gagner(p, d, gain);
        p.level().playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, 1);
        String q = r.categorie.equals("equipement") ? "" : ", qualité " + Quality.of(j.qualite).nom.toLowerCase();
        return Reponse.oui(r.nom + (j.lot * r.nombre > 1 ? " x" + j.lot * r.nombre : "") + q + (gain > 0 ? " (+" + gain + " xp)" : "")
                + (r.potion() && m > avant ? ". Maîtrise " + m + "/5 !" : "."));
    }

    static long jour() { return java.time.LocalDate.now().toEpochDay(); }

    static void gagner(ServerPlayer p, PlayerData d, int xp) {
        if (xp <= 0 || !Rules.gagner(Config.reglages(), d, xp)) return;
        Settings.Rang r = Config.reglages().rang(Config.reglages().rangPour(d.xp));
        dire(p, "Tu deviens " + r.nom + " ! " + r.debloque + ".");
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1, 1);
    }

    // ---------------------------------------------------------------- recherche

    static boolean tableProche(List<StationBlockEntity> labo) { return labo.stream().anyMatch(s -> s.type().equals("table_recherche")); }

    static int attente(ServerPlayer p) {
        Long t = EXPERIENCE.get(p.getUUID());
        return t == null ? 0 : (int) Math.max(0, (t - System.currentTimeMillis() + 999) / 1000);
    }

    public static Reponse experimenter(ServerPlayer p, Set<String> items) {
        Catalog c = Config.catalogue();
        Settings s = c.reglages;
        if (!s.actif("recherche")) return Reponse.non("La recherche est fermée pour le moment.");
        if (!tableProche(laboratoire(p))) return Reponse.non("Il faut une table de recherche à proximité.");
        if (items.size() < 2 || items.size() > 4) return Reponse.non("Choisis de 2 à 4 ingrédients différents.");
        if (attente(p) > 0) return Reponse.non("Laisse retomber les vapeurs : " + attente(p) + " s.");
        Map<String, Integer> un = new LinkedHashMap<>();
        items.forEach(i -> un.put(i, 1));
        if (!Rules.suffisant(un, inventaire(p))) return Reponse.non("Tu n'as pas tous ces ingrédients sur toi.");
        PlayerData d = Store.joueur(p);
        Rules.Resultat r = Rules.experimenter(c, d, items, ALEA);
        if (!r.perdus().isEmpty()) {
            Map<String, Integer> perdus = new LinkedHashMap<>();
            r.perdus().forEach(i -> perdus.put(i, 1));
            consommer(p, perdus, false);
        }
        if (r.xp() > 0) EXPERIENCE.put(p.getUUID(), System.currentTimeMillis() + s.secondesEntreExperiences * 1000L);
        gagner(p, d, r.xp());
        String perte = r.perdus().isEmpty() ? " Aucun ingrédient perdu." : " Ingrédients perdus : " + r.perdus().size() + ".";
        return switch (r.issue()) {
            case DECOUVERTE -> {
                son(p, SoundEvents.PLAYER_LEVELUP);
                yield Reponse.oui("Découverte : " + r.recette().nom + " ! (+" + r.xp() + " xp)");
            }
            case INDICE -> {
                donner(p, new ItemStack(Registre.NOTES.get()), 1);
                son(p, SoundEvents.BOOK_PAGE_TURN);
                yield Reponse.oui("Ces ingrédients s'accordent : un indice est noté dans ton grimoire." + perte);
            }
            case TROP_AVANCEE -> Reponse.non("Le mélange frémit, mais tu n'as pas encore le rang pour le maîtriser.");
            case DEJA_TENTEE -> Reponse.non("Tu as déjà tenté ce mélange, sans résultat.");
            case DEJA_CONNUE -> Reponse.non("Tu connais déjà : " + r.recette().nom + ".");
            case RATEE -> {
                son(p, SoundEvents.FIRE_EXTINGUISH);
                yield Reponse.non("Le mélange tourne et noircit." + perte);
            }
            case INSTABLE -> {
                donner(p, new ItemStack(Registre.INSTABLE.get()), 1);
                son(p, SoundEvents.BREWING_STAND_BREW);
                yield Reponse.non("Tu obtiens une potion instable. À boire à tes risques.");
            }
            case INATTENDUE -> {
                ItemStack e = Donnees.ingredient(Texte.id(ESSENCES.get(ALEA.nextInt(ESSENCES.size()))), 1, 1);
                donner(p, e, 1);
                son(p, SoundEvents.AMETHYST_BLOCK_CHIME);
                yield Reponse.oui("Résultat inattendu : " + e.getHoverName().getString() + " !");
            }
        };
    }

    private static void son(ServerPlayer p, net.minecraft.sounds.SoundEvent s) { p.level().playSound(null, p.blockPosition(), s, SoundSource.BLOCKS, 0.8F, 1); }

    public static Reponse etudier(ServerPlayer p, String id, String variante) {
        Settings s = Config.reglages();
        PlayerData d = Store.joueur(p);
        Recipe r = Config.catalogue().recette(id);
        if (!s.actif("recherche")) return Reponse.non("La recherche est fermée pour le moment.");
        if (r == null || !r.potion() || !d.connait(r) || !(variante.equals(Rules.FORTE) || variante.equals(Rules.LONGUE))) return Reponse.non("Variante inconnue.");
        if (r.effets.isEmpty()) return Reponse.non("Cette potion n'a pas de variante.");
        if (d.savoir(id).variantes.contains(variante)) return Reponse.non("Tu connais déjà cette variante.");
        if (Rules.maitrise(s, d.fabrications(id)) < 3) return Reponse.non("Il faut une maîtrise de 3 sur cette potion.");
        if (!tableProche(laboratoire(p))) return Reponse.non("Il faut une table de recherche à proximité.");
        Map<String, Integer> cout = Map.of(Texte.id("notes_de_recherche"), s.notesParVariante);
        if (!Rules.suffisant(cout, inventaire(p))) return Reponse.non("Il faut " + s.notesParVariante + " notes de recherche.");
        consommer(p, cout, false);
        d.savoir(id).variantes.add(variante);
        d.compter("experiences", 1);
        gagner(p, d, s.xpDecouverte);
        return Reponse.oui("Variante étudiée : " + r.nom + (variante.equals(Rules.FORTE) ? ", version concentrée." : ", version prolongée."));
    }

    public static boolean lireParchemin(ServerPlayer p, ItemStack stack) {
        if (!JobCheck.exiger(p)) return false;
        Catalog c = Config.catalogue();
        PlayerData d = Store.joueur(p);
        String id = Donnees.recetteDuParchemin(stack);
        Recipe r = id.isEmpty() ? Rules.auHasard(c, d, ALEA) : c.recette(id);
        if (r == null) {
            dire(p, id.isEmpty() ? "Ce parchemin ne t'apprend rien de plus à ton rang." : "Cette recette n'existe plus.");
            return false;
        }
        if (d.connait(r)) {
            dire(p, "Tu connais déjà : " + r.nom + ".");
            return false;
        }
        apprendre(p, r);
        return true;
    }

    static void apprendre(ServerPlayer p, Recipe r) {
        PlayerData d = Store.joueur(p);
        int xp = Rules.apprendre(Config.reglages(), d, r);
        dire(p, "Nouvelle recette : " + r.nom + (xp > 0 ? " (+" + xp + " xp)" : ""));
        gagner(p, d, xp);
    }

    /** Un potionniste confirmé transmet une recette à un autre, face à face. */
    static Reponse enseigner(ServerPlayer maitre, ServerPlayer eleve, Recipe r) {
        Settings s = Config.reglages();
        if (!s.actif("enseignement")) return Reponse.non("L'enseignement est fermé pour le moment.");
        if (!JobCheck.potionniste(maitre) || !JobCheck.potionniste(eleve)) return Reponse.non("Il faut être tous les deux potionnistes.");
        PlayerData dm = Store.joueur(maitre), de = Store.joueur(eleve);
        if (maitre == eleve) return Reponse.non("Choisis un autre potionniste.");
        if (s.rangPour(dm.xp) < 3) return Reponse.non("Il faut être " + s.rang(3).nom + " pour enseigner.");
        if (!dm.connait(r) || Rules.maitrise(s, dm.fabrications(r.id)) < 3) return Reponse.non("Il faut une maîtrise de 3 sur cette recette.");
        if (de.connait(r)) return Reponse.non(nom(eleve) + " connaît déjà cette recette.");
        if (s.rangPour(de.xp) + 1 < r.rang) return Reponse.non(nom(eleve) + " n'a pas le rang nécessaire.");
        if (maitre.level() != eleve.level() || maitre.distanceTo(eleve) > 6) return Reponse.non("Rapprochez-vous.");
        apprendre(eleve, r);
        return Reponse.oui(nom(eleve) + " a appris : " + r.nom + ".");
    }

    // ---------------------------------------------------------------- commandes

    private static Reponse contratsFermes() { return Config.reglages().actif("contrats") ? null : Reponse.non("Le tableau des commandes est fermé pour le moment."); }

    public static Reponse creerContrat(ServerPlayer p, String recette, int quantite, int qualite, long recompense, int jours) {
        Reponse off = contratsFermes();
        if (off != null) return off;
        Contracts k = contrats(p);
        Recipe r = Config.catalogue().recette(recette);
        if (r != null && r.secrete) return Reponse.non("Potion inconnue.");
        String e = k.verifier(Config.reglages(), p.getStringUUID(), r, quantite, qualite, recompense, jours);
        if (e != null) return Reponse.non(e);
        FournisseurEcus f = Ecus.actuel();
        if (f == null) return Reponse.non("Aucune monnaie n'est reliée à l'alchimie : préviens un admin.");
        if (!f.retirer(p, recompense, "Commande d'alchimie")) return Reponse.non("Il te faut " + recompense + " écus sur toi.");
        Contrat c = k.creer(p.getStringUUID(), nom(p), r, quantite, qualite, recompense, jours, System.currentTimeMillis());
        annoncer(p.server, "Nouvelle commande de " + nom(p) + " : " + quantite + " x " + r.nom + " pour " + recompense + " écus.");
        return Reponse.oui("Commande n° " + c.id + " affichée. Les " + recompense + " écus sont mis de côté.");
    }

    static void annoncer(MinecraftServer serveur, String message) {
        for (ServerPlayer p : serveur.getPlayerList().getPlayers()) if (JobCheck.potionniste(p)) dire(p, message);
    }

    public static Reponse livrer(ServerPlayer p, int id) {
        Contracts k = contrats(p);
        Contrat c = k.trouver(id);
        if (c == null || c.statut != Contracts.Statut.ACCEPTEE || !c.potionniste.equals(p.getStringUUID())) return Reponse.non("Cette commande n'est pas la tienne.");
        if (c.limite <= System.currentTimeMillis()) return Reponse.non("La date limite est passée.");
        int reste = c.quantite - c.dejaLivre();
        List<Fiole> fioles = new ArrayList<>();
        for (ItemStack s : p.getInventory().items) {
            Fiole f = reste > 0 ? Donnees.fiole(s) : null;
            if (f == null || !k.accepte(c, f)) continue;
            f.nombre = Math.min(reste, s.getCount());
            s.shrink(f.nombre);
            reste -= f.nombre;
            fioles.add(f);
        }
        if (fioles.isEmpty()) return Reponse.non("Tu n'as aucune fiole qui convient (qualité " + Quality.of(c.qualiteMin).nom.toLowerCase() + " au moins).");
        p.containerMenu.broadcastChanges();
        int livrees = fioles.stream().mapToInt(f -> f.nombre).sum();
        boolean fini = k.livrer(c, fioles);
        PlayerData d = Store.joueur(p);
        d.compter("vendues", livrees);
        if (!fini) return Reponse.oui(livrees + " fioles déposées, encore " + reste + " à livrer.");
        d.compter("contrats", 1);
        Recipe r = Config.catalogue().recetteBrute(c.recette);
        int xp = r == null ? 0 : Rules.xpContrat(Config.reglages(), d, r, c.quantite, jour());
        gagner(p, d, xp);
        prevenir(p.server, c.client, "Ta commande n° " + c.id + " est prête : /alchemy contrats puis « Retirer ».");
        Reponse paie = viderBoite(p);
        return Reponse.oui("Commande n° " + c.id + " honorée" + (xp > 0 ? " (+" + xp + " xp). " : ". ") + paie.message());
    }

    static Reponse viderBoite(ServerPlayer p) {
        Contracts.Boite b = contrats(p).boite(p.getStringUUID());
        if (b.vide()) return Reponse.non("Rien à retirer.");
        long ecus = 0;
        if (b.ecus > 0) {
            FournisseurEcus f = Ecus.actuel();
            if (f != null && f.donner(p, b.ecus, "Commande d'alchimie")) {
                ecus = b.ecus;
                b.ecus = 0;
            }
        }
        List<Fiole> fioles = b.fioles;
        b.fioles = new ArrayList<>();
        int n = 0;
        for (Fiole f : fioles) {
            ItemStack modele = Donnees.creer(Config.catalogue(), f, 1);
            if (modele.isEmpty()) {
                b.fioles.add(f); // recette retirée du fichier : gardée jusqu'à son retour
                continue;
            }
            donner(p, modele, f.nombre);
            n += f.nombre;
        }
        if (ecus == 0 && n == 0) return Reponse.non("Retrait impossible pour le moment : préviens un admin.");
        return Reponse.oui("Retiré : " + (ecus > 0 ? ecus + " écus" : "") + (ecus > 0 && n > 0 ? " et " : "") + (n > 0 ? n + " fioles" : "") + ".");
    }
}
