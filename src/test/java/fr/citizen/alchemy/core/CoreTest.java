package fr.citizen.alchemy.core;

import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.*;

/** Règles du métier, vérifiées sans lancer Minecraft : gradle test. */
public class CoreTest {
    private static String defaut(String f) throws Exception { return Files.readString(Path.of("src/main/resources/defaults/" + f + ".json")); }

    private static Catalog catalogue() throws Exception {
        return Catalog.lire(Catalog.GSON.toJson(new Settings()), defaut("recettes"), defaut("ingredients"));
    }

    @Test public void catalogueComplet() throws Exception {
        Catalog c = catalogue();
        assertEquals(43, c.recettes().stream().filter(Recipe::potion).count());
        Set<Set<String>> cles = new HashSet<>();
        for (Recipe r : c.recettes()) if (r.potion()) {
            assertTrue(r.id, r.cle().size() >= 2 && r.cle().size() <= 4);
            assertTrue("combinaison en double : " + r.id, cles.add(r.cle()));
        }
        for (Ingredient i : c.ingredients()) {
            assertFalse("sans usage : " + i.item, c.utilisant(i.item).isEmpty());
            assertFalse("sans lieu : " + i.item, i.lieux.isBlank());
        }
        // tout ingrédient du mod est décrit et peut être obtenu
        Set<String> produits = new HashSet<>(Set.of("cristal_arcanique"));
        Plantes.TOUTES.forEach(e -> produits.add(e.produit()));
        c.recettes().forEach(r -> { if (!r.potion()) produits.add(r.resultat.replace("citizenalchemy:", "")); });
        c.ingredients().forEach(i -> { if (!i.butin.isEmpty() || i.donjon > 0) produits.add(i.item.replace("citizenalchemy:", "")); });
        for (Recipe r : c.recettes()) for (String i : r.ingredients.keySet()) if (i.startsWith("citizenalchemy:"))
            assertTrue("impossible à obtenir : " + i, produits.contains(i.replace("citizenalchemy:", "")));
        Set<Integer> icones = new HashSet<>();
        for (Recipe r : c.recettes()) if (r.potion()) assertTrue(icones.add(r.icone));
    }

    @Test public void trentePlantes() throws Exception {
        Catalog c = catalogue();
        assertEquals(30, Plantes.TOUTES.size());
        Set<String> ids = new HashSet<>(), bienfaits = new HashSet<>();
        for (Plantes.Espece e : Plantes.TOUTES) {
            assertTrue(ids.add(e.id()));
            Ingredient i = c.ingredient("citizenalchemy:" + e.produit());
            assertNotNull(e.id(), i);
            assertEquals(e.id(), e.facilite(), i.facilite);
            assertTrue("bienfait en double : " + e.id(), bienfaits.add(i.bienfait) && !i.bienfait.isBlank());
            assertTrue("sans potion : " + e.id(), c.recettes().stream().anyMatch(r -> r.categorie.equals("medicinale") || r.potion()));
            assertFalse(c.utilisant(i.item).isEmpty());
            assertFalse(e.biomes().isEmpty());
            for (int a = 0; a < 4; a++)
                assertTrue(Files.exists(Path.of("src/main/resources/assets/citizenalchemy/textures/block/plante_" + e.id() + "_" + a + ".png")));
        }
        // une plante facile donne de meilleures chances qu'une plante délicate
        int facile = Rules.bonusFacilite(c, c.recette("tisane_camomille")), dur = Rules.bonusFacilite(c, c.recette("philtre_mandragore"));
        assertEquals(8, facile);
        assertEquals(-8, dur);
        assertEquals(0, Rules.bonusFacilite(c, c.recette("serpe_fer")));
        assertTrue(Rules.chances(c.reglages, 20 + facile)[0] < Rules.chances(c.reglages, 20 + dur)[0]);
    }

    @Test public void infusions() throws Exception {
        Catalog c = catalogue();
        List<Recipe> l = c.recettes().stream().filter(r -> r.categorie.equals("infusion")).toList();
        assertEquals(6, l.size());
        for (Recipe r : l) {
            assertEquals("chaudron_alchimique", r.station);
            assertTrue(r.ingredients.containsKey("minecraft:water_bucket"));
            for (int niveau = 1; niveau <= 3; niveau++) assertEquals("toujours 5 minutes", 300, Rules.secondes(c.reglages, r, niveau, 3));
            assertTrue("inutilisée : " + r.id, c.utilisant(r.resultat).stream().anyMatch(Recipe::potion));
        }
    }

    /** Chaque recette doit être faisable à son rang : ses préparations et sa station ne demandent pas un rang supérieur. */
    @Test public void aucuneRecetteBloquee() throws Exception {
        Catalog c = catalogue();
        for (Recipe r : c.recettes()) {
            for (String i : r.ingredients.keySet()) for (Recipe p : c.recettes())
                if (p.resultat.equals(i)) assertTrue(r.id + " demande " + p.id, p.rang <= r.rang);
            for (Recipe p : c.recettes()) if (p.resultat.equals("citizenalchemy:" + r.station)) assertTrue(r.id + " : station " + p.rang, p.rang <= r.rang);
            if (r.niveauStation == 2) assertTrue(r.rang >= c.recette("kit_2").rang);
            if (r.niveauStation == 3) assertTrue(r.rang >= c.recette("kit_3").rang);
        }
    }

    @Test public void qualite() {
        Settings s = new Settings();
        int debutant = Rules.score(s, 1, 1, 0, 0), maitre = Rules.score(s, 5, 3, 5, 1);
        for (int score = 0; score <= maitre; score++) {
            int[] p = Rules.chances(s, score);
            assertEquals(100, p[0] + p[1] + p[2] + p[3]);
        }
        assertTrue("un débutant rate surtout", Rules.chances(s, debutant)[0] >= 50);
        assertEquals("pas de légendaire au début", 0, Rules.chances(s, debutant)[3]);
        assertTrue("le sommet vise la légende", Rules.chances(s, maitre)[3] >= 60);
        Random rng = new Random(1);
        int[] n = new int[4];
        for (int i = 0; i < 100_000; i++) n[Rules.tirer(s, 40, rng).ordinal()]++;
        int[] p = Rules.chances(s, 40);
        for (int i = 0; i < 4; i++) assertEquals(p[i], n[i] / 1000.0, 1.5);
    }

    @Test public void effetsSelonQualite() throws Exception {
        Catalog c = catalogue();
        Recipe r = c.recette("elixir_force");
        int[] d = new int[4];
        for (Quality q : Quality.values()) d[q.ordinal()] = Rules.effets(c.reglages, r, q, "").get(0).secondes;
        assertTrue(d[0] < d[1] && d[1] < d[2] && d[2] < d[3]);
        assertEquals(2, Rules.effets(c.reglages, r, Quality.LEGENDAIRE, "").get(0).niveau);
        assertEquals(2, Rules.effets(c.reglages, r, Quality.NORMALE, Rules.FORTE).get(0).niveau);
        assertTrue(Rules.effets(c.reglages, r, Quality.NORMALE, Rules.LONGUE).get(0).secondes > d[1]);
        assertEquals(0, Rules.effets(c.reglages, c.recette("elixir_guerison"), Quality.LEGENDAIRE, "").get(0).secondes);
    }

    @Test public void pasDXpInfinie() throws Exception {
        Catalog c = catalogue();
        PlayerData d = new PlayerData();
        Recipe r = c.recette("antidote");
        int total = 0;
        for (int i = 0; i < 500; i++) total += Rules.xpFabrication(c.reglages, d, r, 1, 10);
        assertEquals("5 pleines, 5 à moitié, 10 à 20 %", 5 * 8 + 5 * 4 + 10, total);
        assertEquals(0, Rules.xpFabrication(c.reglages, d, r, 6, 10));
        assertEquals("nouveau jour", 8, Rules.xpFabrication(c.reglages, d, r, 1, 11));
        int jour = 0;
        for (Recipe x : c.recettes()) jour += Rules.xpFabrication(c.reglages, d, x, 64, 12);
        assertTrue(jour <= c.reglages.xpFabricationMaxParJour);
        assertTrue(Rules.gagner(c.reglages, d, 300));
        assertEquals(2, c.reglages.rangPour(d.xp));
        Rules.gagner(c.reglages, d, -5000);
        assertEquals(0, d.xp);
    }

    @Test public void recherche() throws Exception {
        Catalog c = catalogue();
        PlayerData d = new PlayerData();
        Recipe r = c.recette("potion_vitalite");
        Rules.Resultat ok = Rules.experimenter(c, d, r.cle(), new Random(1));
        assertEquals(Rules.Issue.DECOUVERTE, ok.issue());
        assertTrue(d.connait(r) && ok.xp() == 80);
        assertEquals(Rules.Issue.DEJA_CONNUE, Rules.experimenter(c, d, r.cle(), new Random(1)).issue());

        Recipe dragon = c.recette("elixir_dragon");
        Rules.Resultat haut = Rules.experimenter(c, d, dragon.cle(), new Random(1));
        assertEquals(Rules.Issue.TROP_AVANCEE, haut.issue());
        assertTrue(haut.perdus().isEmpty() && !d.connait(dragon));

        Set<String> partiel = Set.of("citizenalchemy:infusion_cicatrisante", "citizenalchemy:pollen_dore");
        Rules.Resultat indice = Rules.experimenter(c, d, partiel, new Random(1));
        assertEquals(Rules.Issue.INDICE, indice.issue());
        assertEquals("elixir_regeneration", indice.recette().id);
        assertEquals(partiel, d.savoir("elixir_regeneration").indices);
        assertFalse(d.connait(indice.recette()));
        assertEquals(Rules.Issue.DEJA_TENTEE, Rules.experimenter(c, d, partiel, new Random(1)).issue());

        Set<Rules.Issue> vues = new HashSet<>();
        Random rng = new Random(7);
        for (int i = 0; i < 300; i++) vues.add(Rules.experimenter(c, d, Set.of("minecraft:dirt", "minecraft:x" + i), rng).issue());
        assertEquals(Set.of(Rules.Issue.RATEE, Rules.Issue.INSTABLE, Rules.Issue.INATTENDUE), vues);
    }

    @Test public void pieces() {
        int[] v = {1000, 100, 10, 1};
        assertNull(Rules.payer(v, new long[]{0, 0, 1, 5}, 16));
        Random rng = new Random(3);
        for (int i = 0; i < 20_000; i++) {
            long[] a = {rng.nextInt(3), rng.nextInt(12), rng.nextInt(12), rng.nextInt(30)};
            long total = a[0] * 1000 + a[1] * 100 + a[2] * 10 + a[3], m = 1 + rng.nextInt(4000);
            long[] p = Rules.payer(v, a, m);
            if (total < m) { assertNull(p); continue; }
            long pris = 0;
            for (int k = 0; k < 4; k++) { assertTrue(p[k] <= a[k] && p[k] >= 0); pris += p[k] * v[k]; }
            assertEquals(m, pris - p[4]);
            assertTrue(p[4] >= 0);
            long rendu = 0;
            long[] r = Rules.monnaie(v, p[4]);
            for (int k = 0; k < 4; k++) rendu += r[k] * v[k];
            assertEquals(p[4], rendu);
        }
    }

    private static Contracts.Fiole f(String r, int q, int n) { return new Contracts.Fiole(r, q, "", "x", n); }

    @Test public void contrats() throws Exception {
        Catalog c = catalogue();
        Settings s = c.reglages;
        Recipe r = c.recette("elixir_guerison");
        Contracts k = new Contracts();
        assertNotNull(k.verifier(s, "cli", r, 0, 1, 10, 1));
        assertNotNull(k.verifier(s, "cli", r, 5, 1, 0, 1));
        assertNotNull(k.verifier(s, "cli", r, 5, 1, -10, 1));
        assertNotNull(k.verifier(s, "cli", c.recette("serpe_fer"), 5, 1, 10, 1));
        assertNull(k.verifier(s, "cli", r, 20, 1, 500, 2));
        Contracts.Contrat a = k.creer("cli", "Client", r, 20, 1, 500, 2, 0);
        assertNotNull("pas sa propre commande", k.accepter(s, a.id, "cli", "Client"));
        assertNull(k.accepter(s, a.id, "pot", "Potio"));
        assertNotNull(k.accepter(s, a.id, "pot2", "Autre"));
        assertNotNull("client bloqué une fois acceptée", k.annuler(a.id, "cli", false));
        assertFalse(k.accepte(a, f(r.id, 0, 1)));
        assertFalse(k.livrer(a, List.of(f(r.id, 1, 12))));
        assertThrows(IllegalStateException.class, () -> k.livrer(a, List.of(f(r.id, 1, 9))));
        assertTrue(k.livrer(a, List.of(f(r.id, 3, 8))));
        assertEquals(500, k.boite("pot").ecus);
        assertEquals(0, k.boite("cli").ecus);
        assertEquals(20, k.boite("cli").fioles.stream().mapToInt(x -> x.nombre).sum());
        assertThrows(IllegalStateException.class, () -> k.livrer(a, List.of(f(r.id, 1, 1))));
        assertNotNull(k.annuler(a.id, "cli", true));

        // expiration : le client récupère ses écus, le potionniste ses fioles, une seule fois
        Contracts.Contrat b = k.creer("cli", "Client", r, 5, 0, 70, 1, 0);
        k.accepter(s, b.id, "pot", "Potio");
        k.livrer(b, List.of(f(r.id, 1, 2)));
        assertEquals(1, k.expirer(s, 86_400_000L).size());
        assertEquals(0, k.expirer(s, 86_400_000L * 2).size());
        assertEquals(70, k.boite("cli").ecus);
        assertEquals(2, k.boite("pot").fioles.stream().mapToInt(x -> x.nombre).sum());

        // commande royale : rien ne revient au royaume
        Contracts.Contrat roy = k.creer("", "Le Royaume", r, 2, 0, 90, 1, 0);
        assertNull(k.accepter(s, roy.id, "pot", "Potio"));
        assertNull(k.abandonner(roy.id, "pot"));
        assertEquals(Contracts.Statut.OUVERTE, roy.statut);
        k.annuler(roy.id, "x", true);
        assertFalse(k.boites.containsKey(""));

        // la sauvegarde relit exactement le même état
        String json = Catalog.COMPACT.toJson(k);
        assertEquals(json, Catalog.COMPACT.toJson(Catalog.COMPACT.fromJson(json, Contracts.class)));
    }

    @Test public void sauvegardeJoueur() throws Exception {
        Catalog c = catalogue();
        PlayerData d = new PlayerData();
        d.nom = "Élise";
        Rules.experimenter(c, d, c.recette("potion_vitalite").cle(), new Random(1));
        Rules.xpFabrication(c.reglages, d, c.recette("antidote"), 3, 5);
        d.savoir("antidote").variantes.add(Rules.FORTE);
        String json = Catalog.COMPACT.toJson(d);
        PlayerData e = Catalog.COMPACT.fromJson(json, PlayerData.class);
        assertEquals(json, Catalog.COMPACT.toJson(e));
        assertTrue(e.connait(c.recette("potion_vitalite")));
    }

    @Test public void fichiersInvalidesRefuses() throws Exception {
        String i = defaut("ingredients"), reg = Catalog.GSON.toJson(new Settings());
        for (String mauvais : List.of(
                "{\"recettes\":[{\"id\":\"a b\",\"ingredients\":{\"x\":1}}]}",
                "{\"recettes\":[{\"id\":\"a\",\"station\":\"four\",\"ingredients\":{\"x\":1}}]}",
                "{\"recettes\":[{\"id\":\"a\",\"ingredients\":{\"x\":0},\"purifie\":true}]}",
                "{\"recettes\":[{\"id\":\"a\",\"ingredients\":{\"x\":1}}]}",
                "{\"recettes\":[{\"id\":\"a\",\"ingredients\":{\"x\":1},\"purifie\":true},{\"id\":\"a\",\"ingredients\":{\"x\":1},\"purifie\":true}]}"))
            assertThrows(IllegalArgumentException.class, () -> Catalog.lire(reg, mauvais, i));
        assertThrows(IllegalArgumentException.class, () -> Catalog.lire("{\"seuilsQualite\":[90,10,20]}", "{\"recettes\":[]}", i));
        Settings vieux = Catalog.lire("{\"aleatoire\":5}", "{\"recettes\":[]}", i).reglages;
        assertEquals(5, vieux.aleatoire);
        assertEquals("clé absente = valeur par défaut", 8, vieux.porteeLaboratoire);
        assertEquals(Map.of("a", 4, "minecraft:redstone", 2), Rules.cout(vieux, recette(), Rules.LONGUE, 2));
    }

    private static Recipe recette() {
        Recipe r = new Recipe();
        r.ingredients.put("a", 2);
        return r;
    }
}
