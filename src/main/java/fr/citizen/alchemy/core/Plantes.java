package fr.citizen.alchemy.core;

import java.util.List;

/** Les trente plantes alchimiques de l'Overworld. Les règles de pousse servent de valeurs de départ à reglages.json. */
public final class Plantes {
    /**
     * @param produit  objet récolté
     * @param graine   objet à planter, vide si la plante ne se cultive pas
     * @param facilite de 1 (très délicate à préparer) à 5 (très facile)
     */
    public record Espece(String id, String produit, String graine, int facilite, int lumiere, int minutes, String outil,
                         boolean nuit, boolean souterraine, int min, int max, double semis, List<String> biomes) {}

    public static final List<String> FACILITES = List.of("Très délicate", "Délicate", "Moyenne", "Facile", "Très facile");

    public static final List<Espece> TOUTES = List.of(
            new Espece("herbe_medicinale", "herbe_medicinale", "graines_herbe_medicinale", 5, 0, 20, "aucun", false, false, 1, 3, 0.8, List.of("#minecraft:is_forest", "minecraft:plains", "minecraft:sunflower_plains", "minecraft:meadow")),
            new Espece("fleur_lunaire", "fleur_lunaire", "bulbe_fleur_lunaire", 3, 7, 60, "serpe", true, false, 1, 2, 0.3, List.of("#minecraft:is_taiga", "minecraft:swamp", "minecraft:dark_forest", "minecraft:grove")),
            new Espece("racine_de_sang", "racine_de_sang", "bouture_racine_de_sang", 3, 0, 45, "serpe", false, false, 1, 2, 0.4, List.of("#minecraft:is_savanna", "#minecraft:is_badlands", "#minecraft:is_jungle", "minecraft:mangrove_swamp")),
            new Espece("lys_dore", "pollen_dore", "graines_lys_dore", 2, 0, 60, "serpe", false, false, 1, 2, 0.3, List.of("minecraft:flower_forest", "minecraft:sunflower_plains", "minecraft:meadow", "minecraft:cherry_grove")),
            new Espece("champignon_spectral", "champignon_spectral", "", 1, 5, 90, "serpe_doree", false, true, 1, 2, 0.4, List.of("minecraft:lush_caves", "minecraft:dripstone_caves", "minecraft:deep_dark")),
            new Espece("camomille", "camomille", "graines_camomille", 5, 0, 20, "aucun", false, false, 1, 3, 0.8, List.of("minecraft:plains", "minecraft:meadow", "minecraft:sunflower_plains")),
            new Espece("lavande", "lavande", "graines_lavande", 5, 0, 20, "aucun", false, false, 1, 3, 0.8, List.of("minecraft:plains", "minecraft:flower_forest", "minecraft:windswept_hills")),
            new Espece("sauge", "sauge", "graines_sauge", 5, 0, 20, "aucun", false, false, 1, 3, 0.8, List.of("minecraft:forest", "minecraft:birch_forest", "minecraft:plains")),
            new Espece("menthe_sauvage", "menthe_sauvage", "graines_menthe_sauvage", 5, 0, 20, "aucun", false, false, 1, 3, 0.8, List.of("#minecraft:is_river", "minecraft:swamp", "minecraft:forest")),
            new Espece("ortie_royale", "ortie_royale", "graines_ortie_royale", 4, 0, 30, "aucun", false, false, 1, 3, 0.7, List.of("#minecraft:is_forest", "minecraft:swamp")),
            new Espece("achillee", "achillee", "graines_achillee", 4, 0, 30, "aucun", false, false, 1, 3, 0.7, List.of("minecraft:meadow", "minecraft:plains", "#minecraft:is_savanna")),
            new Espece("thym_des_pierres", "thym_des_pierres", "graines_thym_des_pierres", 4, 0, 30, "aucun", false, false, 1, 3, 0.7, List.of("minecraft:windswept_hills", "minecraft:windswept_gravelly_hills", "minecraft:stony_peaks", "#minecraft:is_badlands")),
            new Espece("romarin", "romarin", "graines_romarin", 4, 0, 30, "aucun", false, false, 1, 3, 0.7, List.of("#minecraft:is_savanna", "minecraft:windswept_savanna", "minecraft:sunflower_plains")),
            new Espece("consoude", "consoude", "graines_consoude", 4, 0, 30, "aucun", false, false, 1, 3, 0.7, List.of("minecraft:swamp", "minecraft:mangrove_swamp", "#minecraft:is_river")),
            new Espece("millepertuis", "millepertuis", "graines_millepertuis", 4, 0, 30, "aucun", false, false, 1, 3, 0.7, List.of("minecraft:forest", "minecraft:flower_forest", "minecraft:meadow")),
            new Espece("valeriane", "valeriane", "graines_valeriane", 3, 0, 45, "serpe", false, false, 1, 2, 0.45, List.of("minecraft:birch_forest", "minecraft:old_growth_birch_forest", "minecraft:meadow")),
            new Espece("arnica", "arnica", "graines_arnica", 3, 0, 45, "serpe", false, false, 1, 2, 0.45, List.of("minecraft:grove", "minecraft:windswept_forest", "minecraft:stony_peaks", "minecraft:cherry_grove")),
            new Espece("gentiane", "gentiane", "graines_gentiane", 3, 0, 45, "serpe", false, false, 1, 2, 0.45, List.of("minecraft:meadow", "minecraft:windswept_hills", "minecraft:grove")),
            new Espece("angelique", "angelique", "graines_angelique", 3, 0, 45, "serpe", false, false, 1, 2, 0.45, List.of("minecraft:birch_forest", "minecraft:old_growth_birch_forest", "#minecraft:is_river")),
            new Espece("aloes", "aloes", "graines_aloes", 3, 0, 45, "serpe", false, false, 1, 2, 0.45, List.of("minecraft:desert", "#minecraft:is_badlands")),
            new Espece("genevrier", "genevrier", "graines_genevrier", 3, 0, 45, "serpe", false, false, 1, 2, 0.45, List.of("#minecraft:is_taiga", "minecraft:windswept_forest")),
            new Espece("criste_marine", "criste_marine", "graines_criste_marine", 3, 0, 45, "serpe", false, false, 1, 2, 0.45, List.of("#minecraft:is_beach", "minecraft:stony_shore")),
            new Espece("iris_des_marais", "iris_des_marais", "graines_iris_des_marais", 3, 0, 45, "serpe", false, false, 1, 2, 0.45, List.of("minecraft:swamp", "minecraft:mangrove_swamp")),
            new Espece("digitale", "digitale", "graines_digitale", 2, 0, 60, "serpe", false, false, 1, 2, 0.3, List.of("minecraft:dark_forest", "minecraft:forest", "minecraft:old_growth_pine_taiga")),
            new Espece("belladone", "belladone", "graines_belladone", 2, 0, 60, "serpe", false, false, 1, 2, 0.3, List.of("minecraft:dark_forest", "minecraft:swamp")),
            new Espece("ginseng", "ginseng", "graines_ginseng", 2, 0, 60, "serpe", false, false, 1, 2, 0.3, List.of("#minecraft:is_jungle", "minecraft:sparse_jungle")),
            new Espece("edelweiss", "edelweiss", "graines_edelweiss", 2, 0, 60, "serpe", false, false, 1, 2, 0.3, List.of("minecraft:snowy_slopes", "minecraft:grove", "minecraft:frozen_peaks", "minecraft:jagged_peaks")),
            new Espece("lichen_de_givre", "lichen_de_givre", "graines_lichen_de_givre", 2, 4, 60, "serpe", false, false, 1, 2, 0.3, List.of("minecraft:snowy_plains", "minecraft:ice_spikes", "minecraft:snowy_taiga", "minecraft:frozen_peaks")),
            new Espece("orchidee_de_brume", "orchidee_de_brume", "graines_orchidee_de_brume", 1, 4, 90, "serpe_doree", false, false, 1, 2, 0.18, List.of("#minecraft:is_jungle", "minecraft:mangrove_swamp", "minecraft:cherry_grove")),
            new Espece("mandragore", "mandragore", "graines_mandragore", 1, 0, 90, "serpe_doree", false, false, 1, 2, 0.18, List.of("minecraft:dark_forest", "minecraft:old_growth_spruce_taiga", "minecraft:old_growth_pine_taiga")));

    private Plantes() {}

    public static Espece de(String id) {
        for (Espece e : TOUTES) if (e.id.equals(id)) return e;
        return null;
    }
}
