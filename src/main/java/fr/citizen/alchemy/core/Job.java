package fr.citizen.alchemy.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Fabrication en cours dans un équipement, sauvegardée avec le bloc. */
public final class Job {
    public String joueur = "";
    public String joueurNom = "";
    public String recette = "";
    public String variante = "";
    public int lot = 1;
    /** Tirée au lancement par le serveur, révélée seulement à la fin. */
    public int qualite = 1;
    /** Temps de jeu du monde (ticks) : une fabrication reprend là où elle en était après un redémarrage. */
    public long debut;
    public long fin;
    /** Ingrédients rendus si le bloc est détruit trop tôt (l'eau est perdue, son seau a déjà été rendu). */
    public Map<String, Integer> consomme = new LinkedHashMap<>();

    public boolean pret(long temps) { return temps >= fin; }
}
