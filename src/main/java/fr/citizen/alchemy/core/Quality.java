package fr.citizen.alchemy.core;

/** Les quatre qualités d'une fabrication, de la moins bonne à la meilleure. */
public enum Quality {
    MEDIOCRE("Médiocre", 0xFF9A8F86),
    NORMALE("Normale", 0xFFE8DCC0),
    SUPERIEURE("Supérieure", 0xFF6FB7E8),
    LEGENDAIRE("Légendaire", 0xFFFFB52E);

    public final String nom;
    public final int couleur;

    Quality(String nom, int couleur) {
        this.nom = nom;
        this.couleur = couleur;
    }

    public static Quality of(int i) {
        return values()[Math.max(0, Math.min(values().length - 1, i))];
    }

    /** Accepte un numéro (0 à 3) ou un nom, avec ou sans accents. */
    public static Quality parse(String s) {
        if (s == null) return null;
        String n = Texte.simple(s);
        for (Quality q : values()) if (Texte.simple(q.nom).equals(n) || String.valueOf(q.ordinal()).equals(n)) return q;
        return null;
    }
}
