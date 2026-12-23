package fr.citizen.alchemy.core;

/** Ce qui définit une fiole : recette, qualité, variante et auteur. */
public final class Fiole {
    public final String recette;
    public final int qualite;
    public final String variante;
    public final String auteur;

    public Fiole(String recette, int qualite, String variante, String auteur) {
        this.recette = recette;
        this.qualite = qualite;
        this.variante = variante == null ? "" : variante;
        this.auteur = auteur == null ? "" : auteur;
    }
}
