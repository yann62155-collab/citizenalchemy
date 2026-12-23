package fr.citizen.alchemy.api;

import fr.citizen.alchemy.server.Config;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Registre des fournisseurs d'écus. */
public final class Ecus {
    private static final Map<String, FournisseurEcus> FOURNISSEURS = new ConcurrentHashMap<>();

    private Ecus() {}

    public static void enregistrer(String id, FournisseurEcus fournisseur) { FOURNISSEURS.put(id, fournisseur); }

    /** Fournisseur choisi dans reglages.json, ou null s'il n'est pas installé. */
    public static FournisseurEcus actuel() {
        FournisseurEcus f = FOURNISSEURS.get(Config.reglages().fournisseurEcus);
        return f != null && f.disponible() ? f : null;
    }
}
