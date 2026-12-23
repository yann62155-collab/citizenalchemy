package fr.citizen.alchemy.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Une recette de recettes.json. Les champs portent le nom utilisé dans le fichier. */
public final class Recipe {
    public static final class Effet {
        public String effet = "";
        public int niveau = 1;
        public int secondes = 60;

        public Effet() {}

        public Effet(String effet, int niveau, int secondes) {
            this.effet = effet;
            this.niveau = niveau;
            this.secondes = secondes;
        }
    }

    public String id = "";
    public String nom = "";
    public String description = "";
    /** medicinale, offensive, utilitaire, mysterieuse, preparation, equipement */
    public String categorie = "preparation";
    /** etabli_alchimique, chaudron_alchimique, alambic_avance, sechoir, distillateur */
    public String station = "etabli_alchimique";
    public int niveauStation = 1;
    public int rang = 1;
    public int secondes = 10;
    /** Vrai : ni le niveau du chaudron ni la taille du lot ne changent la durée (infusions). */
    public boolean tempsFixe = false;
    /** 0 commune, 1 peu commune, 2 rare, 3 épique, 4 légendaire */
    public int rarete = 0;
    public int valeur = 1;
    public int xp = 5;
    public Map<String, Integer> ingredients = new LinkedHashMap<>();
    /** Objet produit ; vide = une fiole portant les effets ci-dessous. */
    public String resultat = "";
    public int nombre = 1;
    public List<Effet> effets = new ArrayList<>();
    /** Retire les effets néfastes (antidote). */
    public boolean purifie = false;
    /** Affections précises que la potion guérit (minecraft:poison, minecraft:nausea...). */
    public List<String> soigne = new ArrayList<>();
    public int icone = 1;
    public boolean secrete = false;
    public boolean depart = false;
    /** Obtention : depart, recherche, donjon, commerce. Texte libre affiché dans le grimoire. */
    public String obtention = "recherche";
    public boolean active = true;

    public boolean potion() { return resultat == null || resultat.isBlank(); }

    /** Ingrédients qui comptent pour les expériences : la fiole vide n'en fait pas partie. */
    public Set<String> cle() {
        Set<String> s = new LinkedHashSet<>(ingredients.keySet());
        s.remove("minecraft:glass_bottle");
        return s;
    }
}
