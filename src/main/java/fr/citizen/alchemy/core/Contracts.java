package fr.citizen.alchemy.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Commandes passées aux potionnistes. La récompense est versée d'avance par le client et gardée ici ;
 * elle part au potionniste quand toute la commande est livrée, sinon elle est rendue.
 */
public final class Contracts {
    public enum Statut {
        OUVERTE("Ouverte"), ACCEPTEE("Acceptée"), LIVREE("Livrée"), EXPIREE("Expirée"), ANNULEE("Annulée");
        public final String nom;
        Statut(String nom) { this.nom = nom; }
        public boolean finie() { return this == LIVREE || this == EXPIREE || this == ANNULEE; }
    }

    public static final class Fiole {
        public String recette = "";
        public int qualite = 1;
        public String variante = "";
        public String auteur = "";
        public int nombre = 1;

        public Fiole() {}

        public Fiole(String recette, int qualite, String variante, String auteur, int nombre) {
            this.recette = recette;
            this.qualite = qualite;
            this.variante = variante == null ? "" : variante;
            this.auteur = auteur == null ? "" : auteur;
            this.nombre = nombre;
        }
    }

    public static final class Contrat {
        public int id;
        /** vide = commande du royaume */
        public String client = "";
        public String clientNom = "";
        public String recette = "";
        public int quantite;
        public int qualiteMin;
        public long recompense;
        public long limite;
        public long cree;
        public Statut statut = Statut.OUVERTE;
        public String potionniste = "";
        public String potionnisteNom = "";
        public List<Fiole> livre = new ArrayList<>();

        public boolean royal() { return client.isEmpty(); }
        public int dejaLivre() { return livre.stream().mapToInt(f -> f.nombre).sum(); }
    }

    /** Ce qui attend un joueur : écus et fioles à retirer quand il le veut. */
    public static final class Boite {
        public long ecus;
        public List<Fiole> fioles = new ArrayList<>();
        public boolean vide() { return ecus <= 0 && fioles.isEmpty(); }
    }

    public int prochain = 1;
    public long dernierRoyal;
    public List<Contrat> liste = new ArrayList<>();
    public Map<String, Boite> boites = new LinkedHashMap<>();

    public Boite boite(String joueur) { return boites.computeIfAbsent(joueur, k -> new Boite()); }

    public Contrat trouver(int id) {
        for (Contrat c : liste) if (c.id == id) return c;
        return null;
    }

    public long ouvertsDe(String client) { return liste.stream().filter(c -> c.client.equals(client) && !c.statut.finie()).count(); }
    public long acceptesPar(String p) { return liste.stream().filter(c -> c.potionniste.equals(p) && c.statut == Statut.ACCEPTEE).count(); }

    /** Vérifie une demande avant tout prélèvement. @return message d'erreur, ou null si tout va bien */
    public String verifier(Settings s, String client, Recipe r, int quantite, int qualiteMin, long recompense, int jours) {
        if (r == null || !r.potion()) return "Potion inconnue.";
        if (quantite < 1 || quantite > s.contratQuantiteMax) return "Quantité entre 1 et " + s.contratQuantiteMax + ".";
        if (qualiteMin < 0 || qualiteMin > 3) return "Qualité inconnue.";
        if (recompense < 1 || recompense > s.contratRecompenseMax) return "Récompense entre 1 et " + s.contratRecompenseMax + " écus.";
        if (jours < 1 || jours > s.contratJoursMax) return "Délai entre 1 et " + s.contratJoursMax + " jours.";
        if (!client.isEmpty() && ouvertsDe(client) >= s.contratsMaxParClient) return "Tu as déjà " + s.contratsMaxParClient + " commandes en cours.";
        return null;
    }

    public Contrat creer(String client, String nom, Recipe r, int quantite, int qualiteMin, long recompense, int jours, long now) {
        Contrat c = new Contrat();
        c.id = prochain++;
        c.client = client;
        c.clientNom = nom;
        c.recette = r.id;
        c.quantite = quantite;
        c.qualiteMin = qualiteMin;
        c.recompense = recompense;
        c.cree = now;
        c.limite = now + jours * 86_400_000L;
        liste.add(c);
        return c;
    }

    public String accepter(Settings s, int id, String joueur, String nom) {
        Contrat c = trouver(id);
        if (c == null || c.statut != Statut.OUVERTE) return "Cette commande n'est plus disponible.";
        if (c.client.equals(joueur)) return "Tu ne peux pas accepter ta propre commande.";
        if (acceptesPar(joueur) >= s.contratsAcceptesMax) return "Termine d'abord tes " + s.contratsAcceptesMax + " commandes en cours.";
        c.statut = Statut.ACCEPTEE;
        c.potionniste = joueur;
        c.potionnisteNom = nom;
        return null;
    }

    public boolean accepte(Contrat c, Fiole f) { return f.recette.equals(c.recette) && f.qualite >= c.qualiteMin; }

    /** Dépose des fioles déjà retirées de l'inventaire. @return vrai si la commande est complète : le potionniste est alors crédité. */
    public boolean livrer(Contrat c, List<Fiole> fioles) {
        if (c.statut != Statut.ACCEPTEE) throw new IllegalStateException("commande non acceptée");
        for (Fiole f : fioles) if (!accepte(c, f)) throw new IllegalStateException("fiole refusée");
        int n = fioles.stream().mapToInt(f -> f.nombre).sum();
        if (n < 1 || c.dejaLivre() + n > c.quantite) throw new IllegalStateException("quantité invalide");
        c.livre.addAll(fioles);
        if (c.dejaLivre() < c.quantite) return false;
        c.statut = Statut.LIVREE;
        boite(c.potionniste).ecus += c.recompense;
        if (!c.royal()) boite(c.client).fioles.addAll(c.livre);
        c.livre = new ArrayList<>();
        return true;
    }

    public String annuler(int id, String joueur, boolean admin) {
        Contrat c = trouver(id);
        if (c == null || c.statut.finie()) return "Cette commande est déjà terminée.";
        if (!admin && !c.client.equals(joueur)) return "Ce n'est pas ta commande.";
        if (!admin && c.statut == Statut.ACCEPTEE) return "Un potionniste y travaille déjà : attends la date limite.";
        clore(c, Statut.ANNULEE);
        return null;
    }

    public String abandonner(int id, String joueur) {
        Contrat c = trouver(id);
        if (c == null || c.statut != Statut.ACCEPTEE || !c.potionniste.equals(joueur)) return "Cette commande n'est pas la tienne.";
        boite(joueur).fioles.addAll(c.livre);
        c.livre = new ArrayList<>();
        c.statut = Statut.OUVERTE;
        c.potionniste = "";
        c.potionnisteNom = "";
        return null;
    }

    private void clore(Contrat c, Statut statut) {
        if (!c.potionniste.isEmpty() && !c.livre.isEmpty()) boite(c.potionniste).fioles.addAll(c.livre);
        c.livre = new ArrayList<>();
        if (!c.royal()) boite(c.client).ecus += c.recompense;
        c.statut = statut;
    }

    /** @return commandes qui viennent d'expirer */
    public List<Contrat> expirer(Settings s, long now) {
        List<Contrat> out = new ArrayList<>();
        for (Contrat c : liste) {
            if (!c.statut.finie() && c.limite <= now) {
                clore(c, Statut.EXPIREE);
                out.add(c);
            }
        }
        long finis = liste.stream().filter(c -> c.statut.finie()).count();
        for (var it = liste.iterator(); it.hasNext() && finis > s.historiqueContrats; ) {
            if (it.next().statut.finie()) {
                it.remove();
                finis--;
            }
        }
        return out;
    }
}
