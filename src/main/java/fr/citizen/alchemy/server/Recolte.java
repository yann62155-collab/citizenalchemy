package fr.citizen.alchemy.server;

import fr.citizen.alchemy.Registre;
import fr.citizen.alchemy.block.PlantBlock;
import fr.citizen.alchemy.core.Plantes;
import fr.citizen.alchemy.core.Settings;
import fr.citizen.alchemy.core.Texte;
import fr.citizen.alchemy.item.Donnees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Cueillette et pousse naturelle des plantes. */
public final class Recolte {
    private Recolte() {}

    /** @return vrai si la plante a été cueillie */
    public static boolean cueillir(ServerPlayer p, BlockPos pos, BlockState state, ItemStack outil) {
        if (!JobCheck.exiger(p) || !(state.getBlock() instanceof PlantBlock bloc) || state.getValue(PlantBlock.AGE) < 3) return false;
        ServerLevel level = p.serverLevel();
        Settings.Plante regle = Config.plante(bloc.plante);
        boolean doree = outil.is(Registre.SERPE_DOREE.get()), serpe = doree || outil.is(Registre.SERPE_FER.get());
        if (regle.outil.equals("serpe") && !serpe) return refuser(p, "Il faut une serpe pour cueillir cette plante.");
        if (regle.outil.equals("serpe_doree") && !doree) return refuser(p, "Il faut une serpe dorée pour cueillir cette plante.");
        if (regle.nuitSeulement && !level.isNight()) return refuser(p, "Ses pétales restent clos jusqu'à la nuit.");
        Settings.Zone zone = zone(level, pos, bloc.plante, false);
        if (regle.zoneObligatoire && zone == null) return refuser(p, "Cette plante n'a de vertu que dans certaines régions.");

        RandomSource alea = level.getRandom();
        double n = regle.recolteMin + alea.nextInt(regle.recolteMax - regle.recolteMin + 1);
        if (zone != null) n *= zone.multiplicateur;
        if (Store.de(p.server).evenement()) n *= Config.reglages().multiplicateurEvenement;
        int nombre = (int) n + (alea.nextDouble() < n - (int) n ? 1 : 0);

        int rang = Config.reglages().rangPour(Store.joueur(p).xp);
        double parfaite = doree ? 0.20 + rang * 0.02 : 0, belle = parfaite + (doree ? 0.40 : serpe ? 0.20 : 0.05) + rang * 0.02;
        double t = alea.nextDouble();
        int purete = t < parfaite ? 2 : t < belle ? 1 : 0;

        level.setBlock(pos, state.setValue(PlantBlock.AGE, 0), Block.UPDATE_ALL);
        if (nombre > 0) Block.popResource(level, pos, Donnees.ingredient(Texte.id(Plantes.de(bloc.plante).produit()), nombre, purete));
        String graine = regle.cultivable ? Plantes.de(bloc.plante).graine() : "";
        if (!graine.isEmpty() && alea.nextDouble() < regle.chanceGraine) Block.popResource(level, pos, Donnees.ingredient(Texte.id(graine), 1, 0));
        if (serpe) outil.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1, 0.9F + alea.nextFloat() * 0.2F);
        Store.joueur(p).compter("recoltes", nombre);
        return true;
    }

    private static boolean refuser(ServerPlayer p, String message) {
        p.displayClientMessage(net.minecraft.network.chat.Component.literal(message).withStyle(net.minecraft.ChatFormatting.RED), true);
        return false;
    }

    static Settings.Zone zone(ServerLevel level, BlockPos pos, String plante, boolean interdite) {
        String dim = level.dimension().location().toString();
        for (Settings.Zone z : Config.reglages().zones)
            if (z.interdite == interdite && z.contient(dim, pos.getX(), pos.getZ()) && (z.plantes.isEmpty() || z.plantes.contains(plante))) return z;
        return null;
    }

    static boolean biome(Holder<Biome> biome, List<String> regles) {
        for (String r : regles) {
            ResourceLocation id = ResourceLocation.tryParse(r.startsWith("#") ? r.substring(1) : r);
            if (id == null) continue;
            if (r.startsWith("#") ? biome.is(TagKey.create(Registries.BIOME, id)) : biome.is(id)) return true;
        }
        return false;
    }

    /**
     * Fait pousser quelques plantes sauvages autour d'un point, là où le biome convient. Fonctionne aussi sur une carte
     * déjà générée. @return nombre de plantes posées
     */
    static int semer(ServerLevel level, BlockPos centre, int min, int max, int essais, boolean forcer) {
        RandomSource alea = level.getRandom();
        int poses = 0;
        for (int i = 0; i < essais; i++) {
            double angle = alea.nextDouble() * Math.PI * 2, dist = min + alea.nextDouble() * (max - min);
            int x = centre.getX() + (int) (Math.cos(angle) * dist), z = centre.getZ() + (int) (Math.sin(angle) * dist);
            if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            BlockPos dessous = sousTerre(level, x, z, alea);
            // toutes les plantes du biome ont leur chance, selon leur rareté
            Map<BlockState, BlockPos> possibles = new LinkedHashMap<>();
            Map<BlockState, Double> poids = new LinkedHashMap<>();
            double total = 0;
            for (Plantes.Espece e : Plantes.TOUTES) {
                Settings.Plante regle = Config.reglages().plantes.get(e.id());
                BlockPos pos = regle == null ? null : regle.souterraine ? dessous : surface;
                if (pos == null || regle.chanceSemis <= 0 || !biome(level.getBiome(pos), regle.biomes) || zone(level, pos, e.id(), true) != null) continue;
                BlockState plante = Registre.PLANTES.get(e.id()).get().defaultBlockState().setValue(PlantBlock.AGE, 3);
                if (!placeLibre(level, pos, regle.souterraine) || !plante.canSurvive(level, pos)) continue;
                possibles.put(plante, pos);
                poids.put(plante, regle.chanceSemis);
                total += regle.chanceSemis;
            }
            if (possibles.isEmpty() || !forcer && alea.nextDouble() > 0.5) continue;
            double t = alea.nextDouble() * total;
            for (Map.Entry<BlockState, BlockPos> e : possibles.entrySet()) {
                t -= poids.get(e.getKey());
                if (t > 0) continue;
                if (!dense(level, e.getValue())) {
                    level.setBlock(e.getValue(), e.getKey(), Block.UPDATE_ALL);
                    poses++;
                }
                break;
            }
        }
        return poses;
    }

    private static boolean placeLibre(ServerLevel level, BlockPos pos, boolean souterraine) {
        BlockState ici = level.getBlockState(pos), sol = level.getBlockState(pos.below());
        if (!(ici.isAir() || ici.is(Blocks.SHORT_GRASS) || ici.is(Blocks.FERN) || ici.is(Blocks.SNOW))) return false;
        return souterraine || sol.is(Blocks.GRASS_BLOCK) || sol.is(Blocks.PODZOL) || sol.is(Blocks.COARSE_DIRT) || sol.is(Blocks.MUD)
                || sol.is(Blocks.SNOW_BLOCK) || sol.is(Blocks.STONE) || sol.is(Blocks.CALCITE) || sol.is(Blocks.GRAVEL)
                || sol.is(BlockTags.SAND) || sol.is(BlockTags.TERRACOTTA);
    }

    private static BlockPos sousTerre(ServerLevel level, int x, int z, RandomSource alea) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, -50 + alea.nextInt(90), z);
        if (!level.getBlockState(pos).isAir()) return null;
        for (int i = 0; i < 12; i++) {
            pos.move(0, -1, 0);
            if (!level.getBlockState(pos).isAir()) return pos.above().immutable();
        }
        return null;
    }

    /** Pas plus de trois plantes dans un rayon de 10 blocs. */
    private static boolean dense(ServerLevel level, BlockPos pos) {
        int n = 0;
        for (BlockPos b : BlockPos.betweenClosed(pos.offset(-10, -4, -10), pos.offset(10, 4, 10)))
            if (level.isLoaded(b) && level.getBlockState(b).getBlock() instanceof PlantBlock && ++n >= 3) return true;
        return false;
    }
}
