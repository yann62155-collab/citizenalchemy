package fr.citizen.alchemy.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

/** Règles du métier : qualité, maîtrise, expérience, recherche. Aucune dépendance au jeu, donc entièrement testable. */
public final class Rules {
    public static final String FORTE = "forte";
    public static final String LONGUE = "longue";

    private Rules() {}

    // ---------------------------------------------------------------- maîtrise et qualité

    /** De 0 (jamais fabriquée) à 5. */
    public static int maitrise(Settings s, int fabrications) {
        int m = 0;
        for (int seuil : s.seuilsMaitrise) if (fabrications >= seuil) m++;
        return m;
    }

    /** @param ingredients qualité moyenne des ingrédients, de 0 à 1 */
    public static int score(Settings s, int rang, int niveauStation, int maitrise, double ingredients) {
        return (rang - 1) * s.scoreParRang + (niveauStation - 1) * s.scoreParNiveauStation + maitrise * s.scoreParMaitrise
                + (int) Math.round(Math.max(0, Math.min(1, ingredients)) * s.scoreIngredients);
    }

    /** Points gagnés ou perdus selon la facilité des plantes de la recette. */
    public static int bonusFacilite(Catalog c, Recipe r) {
        int somme = 0, n = 0;
        for (String item : r.ingredients.keySet()) {
            Ingredient i = c.ingredient(item);
            if (i == null || i.facilite == 0) continue;
            somme += i.facilite;
            n++;
        }
        return n == 0 ? 0 : (int) Math.round((somme / (double) n - 3) * c.reglages.scoreParFacilite);
    }

    private static Quality pour(Settings s, int total) {
        int q = 0;
        for (int seuil : s.seuilsQualite) if (total >= seuil) q++;
        return Quality.of(q);
    }

    public static Quality tirer(Settings s, int score, RandomGenerator rng) {
        return pour(s, score + rng.nextInt(s.aleatoire + 1));
    }

    /** Pourcentage exact de chaque qualité, affiché avant de fabriquer. */
    public static int[] chances(Settings s, int score) {
        int n = s.aleatoire + 1;
        int[] c = new int[4];
        for (int i = 0; i < n; i++) c[pour(s, score + i).ordinal()]++;
        int[] p = new int[4];
        int somme = 0, max = 0;
        for (int i = 0; i < 4; i++) {
            p[i] = c[i] * 100 / n;
            somme += p[i];
            if (c[i] > c[max]) max = i;
        }
        p[max] += 100 - somme;
        return p;
    }

    public static int secondes(Settings s, Recipe r, int niveauStation, int lot) {
        if (r.tempsFixe) return r.secondes;
        double t = r.secondes * s.multiplicateurTemps * s.tempsParNiveauStation.get(niveauStation - 1) * (1 + 0.5 * (lot - 1));
        return (int) Math.ceil(t);
    }

    public static int valeur(Settings s, Recipe r, Quality q) {
        return Math.max(1, (int) Math.round(r.valeur * s.valeurParQualite.get(q.ordinal())));
    }

    /** Effets réels d'une fiole selon sa qualité et sa variante. */
    public static List<Recipe.Effet> effets(Settings s, Recipe r, Quality q, String variante) {
        List<Recipe.Effet> out = new ArrayList<>();
        double duree = s.dureeParQualite.get(q.ordinal());
        int bonus = q == Quality.LEGENDAIRE ? s.bonusNiveauLegendaire : 0;
        if (FORTE.equals(variante)) {
            bonus++;
            duree *= 0.5;
        } else if (LONGUE.equals(variante)) {
            duree *= 1.6;
        }
        for (Recipe.Effet e : r.effets)
            out.add(new Recipe.Effet(e.effet, Math.min(10, e.niveau + bonus), e.secondes == 0 ? 0 : Math.max(1, (int) Math.round(e.secondes * duree))));
        return out;
    }

    // ---------------------------------------------------------------- expérience

    /** XP d'une fabrication : dégressive par recette et par jour, avec un plafond quotidien. Met à jour les compteurs. */
    public static int xpFabrication(Settings s, PlayerData d, Recipe r, int lot, long jour) {
        d.nouveauJour(jour);
        int total = 0;
        for (int i = 0; i < lot; i++) {
            int deja = d.craftsDuJour.merge(r.id, 1, Integer::sum) - 1;
            double f = deja < s.craftsPleinXp ? 1 : deja < s.craftsDemiXp ? 0.5 : deja < s.craftsFaibleXp ? 0.2 : 0;
            total += (int) Math.floor(r.xp * f);
        }
        int gain = Math.max(0, Math.min(total, s.xpFabricationMaxParJour - d.xpFabricationDuJour));
        d.xpFabricationDuJour += gain;
        return gain;
    }

    public static int xpContrat(Settings s, PlayerData d, Recipe r, int quantite, long jour) {
        d.nouveauJour(jour);
        int voulu = 10 + quantite * Math.max(1, r.xp / 4);
        int gain = Math.max(0, Math.min(voulu, s.xpContratMaxParJour - d.xpContratDuJour));
        d.xpContratDuJour += gain;
        return gain;
    }

    /** @return vrai si le joueur vient de changer de rang */
    public static boolean gagner(Settings s, PlayerData d, int xp) {
        int avant = s.rangPour(d.xp);
        d.xp = (int) Math.max(0, Math.min(Integer.MAX_VALUE / 2, (long) d.xp + xp));
        return s.rangPour(d.xp) > avant;
    }

    /** @return XP de découverte, 0 si la recette était déjà connue */
    public static int apprendre(Settings s, PlayerData d, Recipe r) {
        if (d.connait(r)) return 0;
        d.savoir(r.id).connue = true;
        d.compter("decouvertes", 1);
        return s.xpDecouverte * (1 + r.rarete);
    }

    // ---------------------------------------------------------------- recherche

    public enum Issue { DECOUVERTE, INDICE, TROP_AVANCEE, DEJA_TENTEE, DEJA_CONNUE, RATEE, INSTABLE, INATTENDUE }

    /** @param perdus ingrédients consommés (un exemplaire de chaque) */
    public record Resultat(Issue issue, Recipe recette, Set<String> perdus, int xp) {}

    public static Resultat experimenter(Catalog c, PlayerData d, Set<String> items, RandomGenerator rng) {
        Settings s = c.reglages;
        String cle = String.join("+", new java.util.TreeSet<>(items));
        Recipe exacte = c.parCombinaison(items);
        if (exacte != null && d.connait(exacte)) return new Resultat(Issue.DEJA_CONNUE, exacte, Set.of(), 0);
        if (exacte != null) {
            if (exacte.rang > s.rangPour(d.xp) + 1) return new Resultat(Issue.TROP_AVANCEE, null, Set.of(), 0);
            int xp = apprendre(s, d, exacte);
            d.compter("experiences", 1);
            return new Resultat(Issue.DECOUVERTE, exacte, Set.copyOf(items), xp);
        }
        if (d.essais.contains(cle)) return new Resultat(Issue.DEJA_TENTEE, null, Set.of(), 0);
        while (d.essais.size() >= 1000) d.essais.remove(d.essais.iterator().next());
        d.essais.add(cle);

        // deux ingrédients justes ou plus : un indice, sans dévoiler les recettes secrètes
        Recipe proche = null;
        int mieux = 1;
        for (Recipe r : c.recettes()) {
            if (!r.potion() || r.secrete || d.connait(r) || r.rang > s.rangPour(d.xp) + 1) continue;
            Set<String> communs = new java.util.HashSet<>(r.cle());
            communs.retainAll(items);
            if (communs.size() > mieux && !d.savoir(r.id).indices.containsAll(communs)) {
                mieux = communs.size();
                proche = r;
            }
        }
        if (proche != null) {
            Set<String> communs = new java.util.LinkedHashSet<>(proche.cle());
            communs.retainAll(items);
            d.savoir(proche.id).indices.addAll(communs);
            d.compter("experiences", 1);
            return new Resultat(Issue.INDICE, proche, perdre(s, items, rng), s.xpIndice);
        }
        double t = rng.nextDouble();
        if (t < s.chanceInstable) return new Resultat(Issue.INSTABLE, null, Set.copyOf(items), 1);
        if (t < s.chanceInstable + s.chanceInattendu) {
            d.compter("experiences", 1);
            return new Resultat(Issue.INATTENDUE, null, Set.copyOf(items), 2);
        }
        return new Resultat(Issue.RATEE, null, perdre(s, items, rng), 1);
    }

    private static Set<String> perdre(Settings s, Set<String> items, RandomGenerator rng) {
        Set<String> out = new java.util.LinkedHashSet<>();
        for (String i : items) if (rng.nextDouble() < s.chancePerteIngredient) out.add(i);
        return out;
    }

    /** Recette au hasard qu'un parchemin trouvé peut enseigner ; null s'il n'y a plus rien à apprendre à ce rang. */
    public static Recipe auHasard(Catalog c, PlayerData d, RandomGenerator rng) {
        int rang = c.reglages.rangPour(d.xp);
        List<Recipe> l = c.recettes().stream().filter(r -> !d.connait(r) && r.rang <= rang + 1).toList();
        return l.isEmpty() ? null : l.get(rng.nextInt(l.size()));
    }

    // ---------------------------------------------------------------- pièces

    /**
     * Quelles pièces retirer pour payer un montant.
     * @param valeurs valeur de chaque pièce, décroissante
     * @return pièces à retirer, avec en dernière case la monnaie à rendre ; null si le joueur n'a pas assez
     */
    public static long[] payer(int[] valeurs, long[] possede, long montant) {
        long total = 0;
        for (int i = 0; i < valeurs.length; i++) total += possede[i] * valeurs[i];
        if (montant < 0 || total < montant) return null;
        long[] out = new long[valeurs.length + 1];
        long reste = montant;
        for (int i = valeurs.length - 1; i >= 0 && reste > 0; i--) {
            long n = Math.min(possede[i], (reste + valeurs[i] - 1) / valeurs[i]);
            out[i] = n;
            reste -= n * valeurs[i];
        }
        out[valeurs.length] = -reste;
        return out;
    }

    public static long[] monnaie(int[] valeurs, long montant) {
        long[] out = new long[valeurs.length];
        for (int i = 0; i < valeurs.length; i++) {
            out[i] = montant / valeurs[i];
            montant %= valeurs[i];
        }
        return out;
    }

    public static boolean suffisant(Map<String, Integer> besoin, Map<String, Integer> possede) {
        for (Map.Entry<String, Integer> e : besoin.entrySet()) if (possede.getOrDefault(e.getKey(), 0) < e.getValue()) return false;
        return true;
    }

    /** Coût complet d'un lot, supplément de variante compris. */
    public static Map<String, Integer> cout(Settings s, Recipe r, String variante, int lot) {
        Map<String, Integer> m = new java.util.LinkedHashMap<>();
        r.ingredients.forEach((k, v) -> m.put(k, v * lot));
        if (FORTE.equals(variante)) m.merge(Texte.id(s.ingredientForte), lot, Integer::sum);
        if (LONGUE.equals(variante)) m.merge(Texte.id(s.ingredientLongue), lot, Integer::sum);
        return m;
    }
}
