package fr.citizen.alchemy.core;

import java.text.Normalizer;
import java.util.Locale;

public final class Texte {
    private Texte() {}

    /** Minuscules sans accents, pour les recherches et les comparaisons. */
    public static String simple(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }

    /** Ajoute l'espace de noms du mod aux identifiants courts. */
    public static String id(String s) {
        if (s == null || s.isBlank()) return "";
        s = s.trim().toLowerCase(Locale.ROOT);
        return s.contains(":") ? s : "citizenalchemy:" + s;
    }

    public static String duree(long secondes) {
        if (secondes < 60) return secondes + " s";
        long m = secondes / 60, s = secondes % 60;
        if (m < 60) return s == 0 ? m + " min" : m + " min " + s + " s";
        long h = m / 60;
        if (h < 48) return h + " h " + (m % 60) + " min";
        return h / 24 + " j " + (h % 24) + " h";
    }
}
