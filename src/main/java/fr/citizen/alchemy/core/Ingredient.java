package fr.citizen.alchemy.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Une fiche de ingredients.json. N'importe quel objet du jeu peut devenir un ingrédient. */
public final class Ingredient {
    public String item = "";
    public String nom = "";
    public int rarete = 0;
    public String description = "";
    public int valeur = 1;
    public String lieux = "";
    public String utilisation = "";
    /** Pour les plantes : bienfait médicinal, et facilité de préparation de 1 (très délicate) à 5 (très facile). 0 = sans objet. */
    public String bienfait = "";
    public int facilite = 0;
    /** créature -> chance (0 à 1) de laisser tomber cet ingrédient */
    public Map<String, Double> butin = new LinkedHashMap<>();
    /** chance par coffre de donjon */
    public double donjon = 0;
}
