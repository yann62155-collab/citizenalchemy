package fr.citizen.alchemy.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Contenu de reglages.json. Toute clé absente du fichier garde la valeur ci-dessous. */
public final class Settings {
    public static final class Rang {
        public String nom;
        public int xp;
        public int lot;
        public String debloque;

        public Rang() {}

        Rang(String nom, int xp, int lot, String debloque) {
            this.nom = nom;
            this.xp = xp;
            this.lot = lot;
            this.debloque = debloque;
        }
    }

    public static final class Plante {
        public double minutesRepousse = 30;
        /** aucun, serpe, serpe_doree */
        public String outil = "aucun";
        public List<String> biomes = new ArrayList<>();
        public int recolteMin = 1;
        public int recolteMax = 2;
        public double chanceGraine = 0.25;
        public boolean cultivable = true;
        public boolean nuitSeulement = false;
        public boolean souterraine = false;
        /** Si vrai, la récolte n'est possible que dans une zone de récolte qui liste cette plante. */
        public boolean zoneObligatoire = false;
        public double chanceSemis = 0.5;
    }

    public static final class Zone {
        public String nom = "";
        public String dimension = "minecraft:overworld";
        public int x1, z1, x2, z2;
        /** vide = toutes les plantes */
        public List<String> plantes = new ArrayList<>();
        public double multiplicateur = 1.5;
        /** Vrai : aucune plante sauvage n'y pousse (ville, spawn...). */
        public boolean interdite = false;

        public boolean contient(String dim, int x, int z) {
            return dimension.equals(dim) && x >= Math.min(x1, x2) && x <= Math.max(x1, x2)
                    && z >= Math.min(z1, z2) && z <= Math.max(z1, z2);
        }
    }

    public Map<String, Boolean> fonctions = new LinkedHashMap<>(Map.of(
            "recherche", true, "contrats", true, "semisNaturel", true, "butin", true, "enseignement", true));

    /** Métier de Citizen Métiers autorisé à pratiquer l'alchimie. */
    public String metier = "potionniste";
    public boolean adminsPassent = true;

    public List<Rang> rangs = new ArrayList<>(List.of(
            new Rang("Apprenti", 0, 1, "Potions simples, séchoir et récolte"),
            new Rang("Initié", 300, 2, "Distillateur, lots de 2 fioles"),
            new Rang("Alchimiste", 1000, 3, "Laboratoire de niveau 2, enseignement, lots de 3"),
            new Rang("Maître Potionniste", 2500, 4, "Potions mystérieuses, lots de 4"),
            new Rang("Grand Alchimiste", 6000, 6, "Laboratoire de niveau 3, Élixir du Dragon, lots de 6")));

    // --- qualité ---
    public int scoreParRang = 8;
    public int scoreParNiveauStation = 8;
    public int scoreParMaitrise = 6;
    /** points apportés par des ingrédients tous parfaits */
    public int scoreIngredients = 20;
    /** points par cran de facilité des plantes, autour de la moyenne (3) : une plante facile aide, une plante délicate gêne */
    public int scoreParFacilite = 4;
    public int aleatoire = 25;
    public List<Integer> seuilsQualite = new ArrayList<>(List.of(18, 52, 88));
    public List<Double> dureeParQualite = new ArrayList<>(List.of(0.6, 1.0, 1.4, 1.8));
    public List<Double> valeurParQualite = new ArrayList<>(List.of(0.5, 1.0, 1.8, 4.0));
    public int bonusNiveauLegendaire = 1;
    public List<Double> tempsParNiveauStation = new ArrayList<>(List.of(1.0, 0.8, 0.6));
    public double multiplicateurTemps = 1.0;
    public List<Integer> seuilsMaitrise = new ArrayList<>(List.of(1, 5, 15, 30, 60));

    // --- expérience ---
    public int craftsPleinXp = 5;
    public int craftsDemiXp = 10;
    public int craftsFaibleXp = 20;
    public int xpFabricationMaxParJour = 400;
    public int xpContratMaxParJour = 200;
    public int xpDecouverte = 40;
    public int xpIndice = 6;
    public int xpMaitrise = 25;

    // --- recherche ---
    public int secondesEntreExperiences = 8;
    public double chanceInstable = 0.20;
    public double chanceInattendu = 0.15;
    public double chancePerteIngredient = 0.5;
    public int notesParVariante = 3;
    public String ingredientForte = "minecraft:glowstone_dust";
    public String ingredientLongue = "minecraft:redstone";

    // --- laboratoire ---
    public int porteeLaboratoire = 8;

    // --- contrats ---
    public Map<String, Integer> pieces = new LinkedHashMap<>();
    /** Fournisseur d'écus : "pieces" (pièces physiques) ou l'identifiant d'un pont enregistré par un autre mod. */
    public String fournisseurEcus = "pieces";
    public int contratsMaxParClient = 5;
    public int contratsAcceptesMax = 5;
    public int contratQuantiteMax = 256;
    public int contratRecompenseMax = 1_000_000;
    public int contratJoursMax = 14;
    public int historiqueContrats = 200;
    /** 0 = le royaume ne commande que par /alchemy admin contrat. Sinon, délai en heures entre deux commandes automatiques. */
    public int contratRoyalHeures = 0;
    public double contratRoyalMultiplicateur = 1.2;

    // --- récolte ---
    public Map<String, Plante> plantes = new LinkedHashMap<>();
    public List<Zone> zones = new ArrayList<>();
    public int semisSecondes = 20;
    public int semisDistanceSpawn = 200;
    public double chanceCristalAmethyste = 0.25;
    public double chanceParcheminDonjon = 0.12;
    public List<String> coffresDonjon = new ArrayList<>(List.of(
            "minecraft:chests/simple_dungeon", "minecraft:chests/abandoned_mineshaft", "minecraft:chests/stronghold_library",
            "minecraft:chests/ancient_city", "minecraft:chests/desert_pyramid", "minecraft:chests/jungle_temple",
            "minecraft:chests/woodland_mansion", "minecraft:chests/nether_bridge", "minecraft:chests/bastion_treasure",
            "minecraft:chests/end_city_treasure"));
    public double multiplicateurEvenement = 2.0;

    public Settings() {
        pieces.put("citizeneconomy:coin_platinum", 1000);
        pieces.put("citizeneconomy:coin_gold", 100);
        pieces.put("citizeneconomy:coin_silver", 10);
        pieces.put("citizeneconomy:coin_bronze", 1);
        for (Plantes.Espece e : Plantes.TOUTES) {
            Plante p = new Plante();
            p.minutesRepousse = e.minutes();
            p.outil = e.outil();
            p.cultivable = !e.graine().isEmpty();
            p.nuitSeulement = e.nuit();
            p.souterraine = e.souterraine();
            p.recolteMin = e.min();
            p.recolteMax = e.max();
            p.chanceSemis = e.semis();
            p.biomes.addAll(e.biomes());
            plantes.put(e.id(), p);
        }
    }

    public boolean actif(String fonction) { return fonctions.getOrDefault(fonction, true); }

    public int rangPour(int xp) {
        int r = 1;
        for (int i = 0; i < rangs.size(); i++) if (xp >= rangs.get(i).xp) r = i + 1;
        return r;
    }

    public Rang rang(int r) { return rangs.get(Math.max(0, Math.min(rangs.size() - 1, r - 1))); }

    /** Refuse un fichier incohérent avant de l'appliquer. */
    public void verifier() {
        exiger(rangs != null && rangs.size() == 5, "rangs : il faut exactement 5 rangs");
        for (int i = 0; i < 5; i++) {
            Rang r = rangs.get(i);
            exiger(r.nom != null && r.lot >= 1 && r.lot <= 16, "rangs : nom manquant ou lot hors de 1 à 16");
            exiger(i == 0 ? r.xp == 0 : r.xp > rangs.get(i - 1).xp, "rangs : le premier commence à 0 xp et les suivants sont croissants");
        }
        exiger(seuilsQualite.size() == 3 && seuilsQualite.get(0) <= seuilsQualite.get(1) && seuilsQualite.get(1) <= seuilsQualite.get(2),
                "seuilsQualite : 3 nombres croissants");
        exiger(dureeParQualite.size() == 4 && valeurParQualite.size() == 4, "dureeParQualite et valeurParQualite : 4 nombres");
        exiger(tempsParNiveauStation.size() == 3, "tempsParNiveauStation : 3 nombres");
        exiger(seuilsMaitrise.size() == 5, "seuilsMaitrise : 5 nombres");
        exiger(aleatoire >= 0 && multiplicateurTemps > 0, "aleatoire et multiplicateurTemps doivent être positifs");
        exiger(porteeLaboratoire >= 2 && porteeLaboratoire <= 16, "porteeLaboratoire : de 2 à 16");
        exiger(semisSecondes >= 1, "semisSecondes : au moins 1");
        for (Map.Entry<String, Integer> p : pieces.entrySet())
            exiger(p.getValue() != null && p.getValue() > 0, "pieces : valeur invalide pour " + p.getKey());
        for (Map.Entry<String, Plante> p : plantes.entrySet())
            exiger(p.getValue().minutesRepousse > 0 && p.getValue().recolteMin >= 0 && p.getValue().recolteMax >= p.getValue().recolteMin,
                    "plantes : valeurs invalides pour " + p.getKey());
    }

    private static void exiger(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }
}
