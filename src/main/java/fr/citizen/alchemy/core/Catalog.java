package fr.citizen.alchemy.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Ensemble immuable en jeu : réglages, recettes et ingrédients. Remplacé d'un bloc par /alchemy reload. */
public final class Catalog {
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    public static final Gson COMPACT = new GsonBuilder().disableHtmlEscaping().create();

    public static final Map<String, String> STATIONS = new LinkedHashMap<>();
    public static final Map<String, String> CATEGORIES = new LinkedHashMap<>();
    public static final List<String> RARETES = List.of("Commune", "Peu commune", "Rare", "Épique", "Légendaire");

    static {
        STATIONS.put("etabli_alchimique", "Établi alchimique");
        STATIONS.put("chaudron_alchimique", "Chaudron alchimique");
        STATIONS.put("alambic_avance", "Alambic avancé");
        STATIONS.put("sechoir", "Séchoir à plantes");
        STATIONS.put("distillateur", "Distillateur");
        STATIONS.put("table_recherche", "Table de recherche");
        CATEGORIES.put("medicinale", "Médicinale");
        CATEGORIES.put("offensive", "Offensive");
        CATEGORIES.put("utilitaire", "Utilitaire");
        CATEGORIES.put("mysterieuse", "Mystérieuse");
        CATEGORIES.put("infusion", "Infusion");
        CATEGORIES.put("preparation", "Préparation");
        CATEGORIES.put("equipement", "Équipement");
    }

    public static final class FichierRecettes { public List<Recipe> recettes = new ArrayList<>(); }
    public static final class FichierIngredients { public List<Ingredient> ingredients = new ArrayList<>(); }

    public final Settings reglages;
    private final Map<String, Recipe> recettes = new LinkedHashMap<>();
    private final Map<String, Ingredient> ingredients = new LinkedHashMap<>();

    public Catalog(Settings reglages, FichierRecettes r, FichierIngredients ing) {
        if (reglages == null || r == null || ing == null) throw new IllegalArgumentException("fichier vide");
        this.reglages = reglages;
        reglages.verifier();
        for (Ingredient i : ing.ingredients) {
            i.item = Texte.id(i.item);
            if (i.facilite < 0 || i.facilite > 5) throw new IllegalArgumentException("ingredients.json : facilite de 0 à 5 pour " + i.item);
            if (i.item.isEmpty()) throw new IllegalArgumentException("ingredients.json : un ingrédient n'a pas d'item");
            if (ingredients.put(i.item, i) != null) throw new IllegalArgumentException("ingredients.json : " + i.item + " est en double");
        }
        for (Recipe x : r.recettes) ajouter(x);
    }

    public static Catalog lire(String reglages, String recettes, String ingredients) {
        return new Catalog(GSON.fromJson(reglages, Settings.class), GSON.fromJson(recettes, FichierRecettes.class),
                GSON.fromJson(ingredients, FichierIngredients.class));
    }

    private void ajouter(Recipe x) {
        String ou = "recettes.json, « " + x.id + " » : ";
        if (x.id == null || !x.id.matches("[a-z0-9_]{1,64}")) throw new IllegalArgumentException(ou + "id invalide (a-z, 0-9, _)");
        if (!STATIONS.containsKey(x.station) || x.station.equals("table_recherche")) throw new IllegalArgumentException(ou + "station inconnue " + x.station);
        if (!CATEGORIES.containsKey(x.categorie)) throw new IllegalArgumentException(ou + "catégorie inconnue " + x.categorie);
        if (x.rang < 1 || x.rang > 5) throw new IllegalArgumentException(ou + "rang de 1 à 5");
        if (x.niveauStation < 1 || x.niveauStation > 3) throw new IllegalArgumentException(ou + "niveauStation de 1 à 3");
        if (x.rarete < 0 || x.rarete > 4) throw new IllegalArgumentException(ou + "rarete de 0 à 4");
        if (x.ingredients == null || x.ingredients.isEmpty()) throw new IllegalArgumentException(ou + "aucun ingrédient");
        if (x.secondes < 0 || x.nombre < 1 || x.nombre > 64) throw new IllegalArgumentException(ou + "secondes ou nombre invalide");
        Map<String, Integer> propre = new LinkedHashMap<>();
        x.ingredients.forEach((k, v) -> {
            if (v == null || v < 1 || v > 64) throw new IllegalArgumentException(ou + "quantité invalide pour " + k);
            propre.merge(Texte.id(k), v, Integer::sum);
        });
        x.ingredients = propre;
        x.resultat = x.resultat == null || x.resultat.isBlank() ? "" : Texte.id(x.resultat);
        if (x.effets == null) x.effets = new ArrayList<>();
        for (Recipe.Effet e : x.effets) {
            e.effet = Texte.id(e.effet);
            if (e.niveau < 1 || e.niveau > 10 || e.secondes < 0) throw new IllegalArgumentException(ou + "effet invalide " + e.effet);
        }
        if (x.soigne == null) x.soigne = new ArrayList<>();
        x.soigne.replaceAll(Texte::id);
        if (x.potion() && x.effets.isEmpty() && x.soigne.isEmpty() && !x.purifie) throw new IllegalArgumentException(ou + "une potion doit avoir un effet");
        if (recettes.put(x.id, x) != null) throw new IllegalArgumentException(ou + "id en double");
    }

    public Recipe recette(String id) {
        Recipe r = id == null ? null : recettes.get(id);
        return r != null && r.active ? r : null;
    }

    /** Même désactivée : une fiole déjà fabriquée doit rester lisible. */
    public Recipe recetteBrute(String id) { return id == null ? null : recettes.get(id); }

    public List<Recipe> recettes() { return recettes.values().stream().filter(r -> r.active).toList(); }
    public Collection<Ingredient> ingredients() { return ingredients.values(); }
    public Ingredient ingredient(String item) { return ingredients.get(item); }

    public List<Recipe> utilisant(String item) {
        return recettes().stream().filter(r -> r.ingredients.containsKey(item)).toList();
    }

    /** Potion dont la combinaison est exactement celle-ci. */
    public Recipe parCombinaison(Set<String> items) {
        for (Recipe r : recettes()) if (r.potion() && r.cle().equals(items)) return r;
        return null;
    }
}
