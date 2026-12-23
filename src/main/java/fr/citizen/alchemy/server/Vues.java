package fr.citizen.alchemy.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.citizen.alchemy.block.StationBlockEntity;
import fr.citizen.alchemy.core.Catalog;
import fr.citizen.alchemy.core.Ingredient;
import fr.citizen.alchemy.core.Job;
import fr.citizen.alchemy.core.PlayerData;
import fr.citizen.alchemy.core.Recipe;
import fr.citizen.alchemy.core.Rules;
import fr.citizen.alchemy.core.Settings;
import fr.citizen.alchemy.item.Donnees;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;

/** Ce que l'interface affiche. Les ingrédients d'une recette inconnue ne quittent jamais le serveur. */
final class Vues {
    private Vues() {}

    static String construire(ServerPlayer p, Service.Reponse reponse, String onglet) {
        Catalog c = Config.catalogue();
        Settings s = c.reglages;
        PlayerData d = Store.joueur(p);
        boolean pot = JobCheck.potionniste(p);
        JsonObject v = new JsonObject();
        if (onglet != null) v.addProperty("ouvrir", onglet);
        if (reponse != null) {
            v.addProperty("ok", reponse.ok());
            v.addProperty("message", reponse.message());
        }
        v.addProperty("potionniste", pot);
        int rang = s.rangPour(d.xp);
        v.addProperty("rang", rang);
        v.addProperty("rangNom", s.rang(rang).nom);
        v.addProperty("lotMax", s.rang(rang).lot);
        v.addProperty("xp", d.xp);
        v.addProperty("xpRang", s.rang(rang).xp);

        if (pot) {
            Map<String, Integer> inv = Service.inventaire(p);
            List<StationBlockEntity> labo = Service.laboratoire(p);
            if (rang < 5) {
                v.addProperty("xpSuivant", s.rang(rang + 1).xp);
                v.addProperty("suivantNom", s.rang(rang + 1).nom);
                v.addProperty("suivantDebloque", s.rang(rang + 1).debloque);
            }
            JsonArray recettes = new JsonArray();
            for (Recipe r : c.recettes()) recettes.add(recette(c, d, r, inv, labo, rang));
            v.add("recettes", recettes);
            JsonArray ingredients = new JsonArray();
            for (Ingredient i : c.ingredients()) ingredients.add(ingredient(c, d, i, inv));
            v.add("ingredients", ingredients);
            v.add("labo", labo(p, labo));
            JsonObject re = new JsonObject();
            re.addProperty("table", Service.tableProche(labo));
            re.addProperty("ouverte", s.actif("recherche"));
            re.addProperty("attente", Service.attente(p));
            re.addProperty("essais", d.essais.size());
            re.addProperty("notes", inv.getOrDefault("citizenalchemy:notes_de_recherche", 0));
            re.addProperty("notesVariante", s.notesParVariante);
            JsonArray dispo = new JsonArray();
            inv.keySet().stream().filter(i -> c.ingredient(i) != null || !c.utilisant(i).isEmpty())
                    .filter(i -> !i.equals("minecraft:glass_bottle")).sorted().forEach(dispo::add);
            re.add("disponibles", dispo);
            v.add("recherche", re);
            v.add("stats", stats(d, c, s));
        }
        return Catalog.COMPACT.toJson(v);
    }

    private static JsonObject recette(Catalog c, PlayerData d, Recipe r, Map<String, Integer> inv, List<StationBlockEntity> labo, int rang) {
        Settings s = c.reglages;
        boolean connue = d.connait(r);
        JsonObject o = new JsonObject();
        o.addProperty("id", r.id);
        o.addProperty("connue", connue);
        o.addProperty("secrete", r.secrete);
        o.addProperty("potion", r.potion());
        o.addProperty("nom", connue || !r.secrete ? r.nom : "Recette secrète");
        o.addProperty("description", connue || !r.secrete ? r.description : "On en parle à voix basse dans les vieilles bibliothèques.");
        o.addProperty("categorie", Catalog.CATEGORIES.get(r.categorie));
        o.addProperty("rarete", r.rarete);
        o.addProperty("rang", r.rang);
        o.addProperty("rangNom", s.rang(r.rang).nom);
        o.addProperty("icone", connue || !r.secrete ? r.icone : 0);
        if (!r.potion()) o.addProperty("resultat", r.resultat);
        o.addProperty("nombre", r.nombre);
        o.addProperty("obtention", obtention(r.obtention));
        PlayerData.Savoir k = d.savoirs.get(r.id);
        JsonArray ing = new JsonArray();
        r.ingredients.forEach((item, n) -> {
            JsonObject i = new JsonObject();
            boolean vu = connue || k != null && k.indices.contains(item);
            i.addProperty("item", vu ? item : "");
            if (connue) {
                i.addProperty("n", n);
                i.addProperty("a", inv.getOrDefault(item, 0));
            }
            ing.add(i);
        });
        o.add("ingredients", ing);
        if (!connue) return o;

        o.addProperty("station", Catalog.STATIONS.get(r.station) + (r.niveauStation > 1 ? " niv. " + r.niveauStation : ""));
        o.addProperty("valeur", r.valeur);
        JsonArray effets = new JsonArray();
        for (Recipe.Effet e : r.effets) effets.add(Donnees.nomEffet(e).getString());
        if (!r.soigne.isEmpty()) effets.add(Donnees.guerit(r).getString());
        if (r.purifie) effets.add("Chasse les effets néfastes");
        o.add("effets", effets);
        int faites = d.fabrications(r.id), m = Rules.maitrise(s, faites);
        o.addProperty("faites", faites);
        o.addProperty("maitrise", m);
        if (m < 5) o.addProperty("prochaine", s.seuilsMaitrise.get(m));
        JsonArray variantes = new JsonArray();
        if (k != null) k.variantes.forEach(variantes::add);
        o.add("variantes", variantes);
        o.addProperty("variantesPossibles", r.potion() && !r.effets.isEmpty());

        StationBlockEntity libre = Service.libre(labo, r);
        int niveau = libre == null ? r.niveauStation : libre.niveau();
        o.addProperty("fixe", r.tempsFixe);
        o.addProperty("secondes", Rules.secondes(s, r, niveau, 1));
        JsonArray chances = new JsonArray();
        for (int x : Rules.chances(s, Rules.score(s, rang, niveau, m, 0) + Rules.bonusFacilite(c, r))) chances.add(x);
        o.add("chances", chances);
        String bloque = rang < r.rang ? "Il faut être " + s.rang(r.rang).nom : libre == null ? "Aucun équipement libre à côté"
                : !Rules.suffisant(r.ingredients, inv) ? "Ingrédients manquants" : "";
        o.addProperty("bloque", bloque);
        return o;
    }

    private static String obtention(String o) {
        return switch (o == null ? "" : o) {
            case "depart" -> "Connue de tout potionniste";
            case "recherche" -> "Table de recherche, parchemin ou autre potionniste";
            case "donjon" -> "Parchemins des donjons, ou expérience audacieuse";
            case "commerce" -> "Parchemins vendus par les marchands";
            default -> o == null ? "" : o;
        };
    }

    private static JsonObject ingredient(Catalog c, PlayerData d, Ingredient i, Map<String, Integer> inv) {
        JsonObject o = new JsonObject();
        o.addProperty("item", i.item);
        o.addProperty("nom", i.nom);
        o.addProperty("rarete", i.rarete);
        o.addProperty("description", i.description);
        o.addProperty("valeur", i.valeur);
        o.addProperty("lieux", i.lieux);
        o.addProperty("utilisation", i.utilisation);
        o.addProperty("bienfait", i.bienfait);
        o.addProperty("facilite", i.facilite);
        o.addProperty("a", inv.getOrDefault(i.item, 0));
        JsonArray l = new JsonArray();
        int inconnues = 0;
        for (Recipe r : c.utilisant(i.item)) {
            if (d.connait(r)) l.add(r.nom);
            else inconnues++;
        }
        o.add("recettes", l);
        o.addProperty("inconnues", inconnues);
        return o;
    }

    private static JsonArray labo(ServerPlayer p, List<StationBlockEntity> labo) {
        JsonArray l = new JsonArray();
        long t = p.level().getGameTime();
        for (StationBlockEntity s : labo) {
            JsonObject o = new JsonObject();
            o.addProperty("x", s.getBlockPos().getX());
            o.addProperty("y", s.getBlockPos().getY());
            o.addProperty("z", s.getBlockPos().getZ());
            o.addProperty("item", "citizenalchemy:" + s.type());
            o.addProperty("nom", Catalog.STATIONS.getOrDefault(s.type(), s.type()));
            o.addProperty("niveau", s.niveau());
            Job j = s.job();
            if (j != null) {
                Recipe r = Config.catalogue().recetteBrute(j.recette);
                o.addProperty("recette", (r == null ? j.recette : r.nom) + (j.lot > 1 ? " x" + j.lot : ""));
                o.addProperty("par", j.joueurNom);
                o.addProperty("mien", j.joueur.equals(p.getStringUUID()));
                o.addProperty("reste", Math.max(0, j.fin - t));
                o.addProperty("total", Math.max(1, j.fin - j.debut));
            }
            l.add(o);
        }
        return l;
    }

    private static JsonObject stats(PlayerData d, Catalog c, Settings s) {
        JsonObject o = new JsonObject();
        o.addProperty("Potions fabriquées", d.stat("potions"));
        o.addProperty("Potions légendaires", d.stat("legendaires"));
        o.addProperty("Recettes découvertes", d.stat("decouvertes"));
        o.addProperty("Recettes maîtrisées", c.recettes().stream().filter(r -> r.potion() && Rules.maitrise(s, d.fabrications(r.id)) >= 5).count());
        o.addProperty("Expériences réussies", d.stat("experiences"));
        o.addProperty("Ingrédients récoltés", d.stat("recoltes"));
        o.addProperty("Temps en alchimie (min)", d.stat("temps_ms") / 60_000);
        return o;
    }
}
