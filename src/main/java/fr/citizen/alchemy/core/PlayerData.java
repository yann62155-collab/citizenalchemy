package fr.citizen.alchemy.core;

import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Tout ce qui est sauvegardé pour un potionniste. */
public final class PlayerData {
    public static final class Savoir {
        public boolean connue;
        public int fabrications;
        public Set<String> indices = new LinkedHashSet<>();
        public Set<String> variantes = new LinkedHashSet<>();
    }

    public String nom = "";
    public int xp;
    public Map<String, Savoir> savoirs = new LinkedHashMap<>();
    /** combinaisons déjà tentées, pour ne pas payer deux fois le même échec */
    public Set<String> essais = new LinkedHashSet<>();
    public Map<String, Long> stats = new LinkedHashMap<>();
    /** "2026-12" -> compteurs du mois : base des futures statistiques mensuelles */
    public Map<String, Map<String, Long>> statsMois = new LinkedHashMap<>();

    public long jour;
    public Map<String, Integer> craftsDuJour = new LinkedHashMap<>();
    public int xpFabricationDuJour;
    public int xpContratDuJour;

    public Savoir savoir(String recette) { return savoirs.computeIfAbsent(recette, k -> new Savoir()); }

    public boolean connait(Recipe r) {
        if (r.depart) return true;
        Savoir s = savoirs.get(r.id);
        return s != null && s.connue;
    }

    public int fabrications(String recette) {
        Savoir s = savoirs.get(recette);
        return s == null ? 0 : s.fabrications;
    }

    public void compter(String cle, long n) {
        if (n <= 0) return;
        stats.merge(cle, n, Long::sum);
        statsMois.computeIfAbsent(YearMonth.now().toString(), k -> new LinkedHashMap<>()).merge(cle, n, Long::sum);
        while (statsMois.size() > 24) statsMois.remove(statsMois.keySet().iterator().next());
    }

    public long stat(String cle) { return stats.getOrDefault(cle, 0L); }

    public void nouveauJour(long j) {
        if (j == jour) return;
        jour = j;
        craftsDuJour.clear();
        xpFabricationDuJour = 0;
        xpContratDuJour = 0;
    }
}
