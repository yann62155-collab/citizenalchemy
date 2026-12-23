package fr.citizen.alchemy.api;

import net.minecraft.server.level.ServerPlayer;

/**
 * Pont entre les commandes d'alchimie et l'argent du serveur. CitizenAlchemy n'a aucune monnaie à lui.
 * Un autre mod (CitizenBilling par exemple) peut fournir sa version avec {@link Ecus#enregistrer} puis l'administrateur
 * met son identifiant dans "fournisseurEcus" de reglages.json. Toutes les méthodes sont appelées sur le thread du serveur.
 */
public interface FournisseurEcus {
    /** Faux : les commandes payées sont refusées, sans rien prélever. */
    boolean disponible();

    long solde(ServerPlayer joueur);

    /** Prélève exactement ce montant ou ne touche à rien. @return vrai si le paiement est fait */
    boolean retirer(ServerPlayer joueur, long montant, String motif);

    /** Verse ce montant ou ne verse rien. @return vrai si le versement est fait */
    boolean donner(ServerPlayer joueur, long montant, String motif);
}
