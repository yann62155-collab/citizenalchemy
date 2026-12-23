package fr.citizen.alchemy.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.citizen.alchemy.CitizenAlchemy;
import fr.citizen.alchemy.Registre;
import fr.citizen.alchemy.api.Ecus;
import fr.citizen.alchemy.api.FournisseurEcus;
import fr.citizen.alchemy.block.PlantBlock;
import fr.citizen.alchemy.block.ShelfBlockEntity;
import fr.citizen.alchemy.block.StationBlock;
import fr.citizen.alchemy.block.StationBlockEntity;
import fr.citizen.alchemy.core.Contracts;
import fr.citizen.alchemy.core.Ingredient;
import fr.citizen.alchemy.core.PlayerData;
import fr.citizen.alchemy.core.Plantes;
import fr.citizen.alchemy.core.Quality;
import fr.citizen.alchemy.core.Recipe;
import fr.citizen.alchemy.core.Rules;
import fr.citizen.alchemy.item.Donnees;
import fr.citizen.alchemy.server.Config;
import fr.citizen.alchemy.server.JobCheck;
import fr.citizen.alchemy.server.Recolte;
import fr.citizen.alchemy.server.Service;
import fr.citizen.alchemy.server.Store;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Vérifications sur un vrai serveur NeoForge : gradle runGameTestServer. Jamais chargées en jeu normal. */
@GameTestHolder(CitizenAlchemy.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AlchemyGameTests {
    private static final Set<UUID> POTIONNISTES = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> BOURSES = new HashMap<>();
    private static final BlockPos ICI = new BlockPos(1, 1, 1);

    static {
        JobCheck.pourTests = POTIONNISTES::contains;
        // tient le rôle des pièces de Citizen Economy, absentes de l'environnement de test
        Ecus.enregistrer("pieces", new FournisseurEcus() {
            @Override public boolean disponible() { return true; }
            @Override public long solde(ServerPlayer j) { return BOURSES.getOrDefault(j.getUUID(), 0L); }
            @Override public boolean retirer(ServerPlayer j, long m, String motif) {
                if (m < 0 || solde(j) < m) return false;
                BOURSES.merge(j.getUUID(), -m, Long::sum);
                return true;
            }
            @Override public boolean donner(ServerPlayer j, long m, String motif) {
                BOURSES.merge(j.getUUID(), m, Long::sum);
                return true;
            }
        });
    }

    private AlchemyGameTests() {}

    @SuppressWarnings("removal")
    private static ServerPlayer joueur(GameTestHelper h, boolean potionniste) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        BlockPos a = h.absolutePos(ICI.east());
        p.moveTo(a.getX() + 0.5, a.getY(), a.getZ() + 0.5);
        if (potionniste) POTIONNISTES.add(p.getUUID());
        else POTIONNISTES.remove(p.getUUID());
        // le joueur fictif garde le même identifiant d'un test à l'autre : on repart d'une fiche neuve
        PlayerData d = Store.joueur(p), neuf = new PlayerData();
        d.xp = 0;
        d.savoirs = neuf.savoirs;
        d.essais = neuf.essais;
        d.stats = neuf.stats;
        d.craftsDuJour = neuf.craftsDuJour;
        d.xpFabricationDuJour = 0;
        return p;
    }

    private static StationBlockEntity poser(GameTestHelper h, String type) {
        h.setBlock(ICI, Registre.STATIONS.get(type).get());
        return (StationBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(ICI));
    }

    private static int compte(ServerPlayer p, Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(item)) n += s.getCount();
        return n;
    }

    private static void donner(ServerPlayer p, String id, int n) { Service.donner(p, new ItemStack(Donnees.objet(id)), n); }

    /** Tout ce que citent les fichiers d'origine existe vraiment en jeu. */
    @GameTest(template = "empty")
    public static void donneesExistantes(GameTestHelper h) {
        for (Recipe r : Config.catalogue().recettes()) {
            for (String i : r.ingredients.keySet()) h.assertTrue(Donnees.objet(i) != null, r.id + " : objet absent " + i);
            if (!r.potion()) h.assertTrue(Donnees.objet(r.resultat) != null, r.id + " : résultat absent");
            for (Recipe.Effet e : r.effets) h.assertTrue(Donnees.effet(e.effet).isPresent(), r.id + " : effet absent " + e.effet);
            for (String s : r.soigne) h.assertTrue(Donnees.effet(s).isPresent(), r.id + " : affection absente " + s);
        }
        for (Ingredient i : Config.catalogue().ingredients()) h.assertTrue(Donnees.objet(i.item) != null, "ingrédient absent " + i.item);
        for (Plantes.Espece e : Plantes.TOUTES) {
            h.assertTrue(Registre.PLANTES.containsKey(e.id()), "bloc absent " + e.id());
            h.assertTrue(e.graine().isEmpty() || Donnees.objet("citizenalchemy:" + e.graine()) != null, "graine absente " + e.id());
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void chaqueRecetteEstFabricable(GameTestHelper h) {
        ServerPlayer p = joueur(h, true);
        PlayerData d = Store.joueur(p);
        d.xp = 10_000;
        for (Recipe r : Config.catalogue().recettes()) {
            d.savoir(r.id).connue = true;
            h.setBlock(ICI, Blocks.AIR);
            StationBlockEntity s = poser(h, r.station);
            h.getLevel().setBlockAndUpdate(s.getBlockPos(), s.getBlockState().setValue(StationBlock.NIVEAU, r.niveauStation));
            p.getInventory().clearContent();
            r.ingredients.forEach((i, n) -> donner(p, i, n));
            Service.Reponse x = Service.fabriquer(p, r.id, "", 1, false);
            h.assertTrue(x.ok(), r.id + " : " + x.message());
            for (String i : r.ingredients.keySet()) h.assertTrue(compte(p, Donnees.objet(i)) == 0, r.id + " : ingrédient non consommé " + i);
            s.job().fin = 0;
            x = Service.recuperer(p, s.getBlockPos());
            h.assertTrue(x.ok(), r.id + " : " + x.message());
            Item attendu = r.potion() ? Registre.ELIXIR.get() : Donnees.objet(r.resultat);
            h.assertTrue(compte(p, attendu) == r.nombre, r.id + " : résultat manquant");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void reserveAuxPotionnistes(GameTestHelper h) {
        ServerPlayer p = joueur(h, false);
        StationBlockEntity s = poser(h, "etabli_alchimique");
        donner(p, "minecraft:glass_bottle", 4);
        donner(p, "citizenalchemy:herbe_medicinale", 8);
        donner(p, "minecraft:honey_bottle", 2);
        JsonObject a = JsonParser.parseString("{\"id\":\"elixir_guerison\",\"variante\":\"\",\"lot\":1,\"meilleurs\":false}").getAsJsonObject();
        h.assertFalse(Service.executer(p, "fabriquer", a).ok(), "Un autre métier ne doit pas fabriquer");
        h.assertTrue(s.job() == null && compte(p, Items.GLASS_BOTTLE) == 4, "Rien ne doit être consommé");
        h.assertFalse(Service.lireParchemin(p, new ItemStack(Registre.PARCHEMIN.get())), "Un autre métier n'apprend rien");
        BlockPos plante = new BlockPos(0, 2, 0);
        h.setBlock(plante.below(), Blocks.GRASS_BLOCK);
        BlockState mure = Registre.PLANTES.get("camomille").get().defaultBlockState().setValue(PlantBlock.AGE, 3);
        h.setBlock(plante, mure);
        h.assertFalse(Recolte.cueillir(p, h.absolutePos(plante), mure, ItemStack.EMPTY), "Un autre métier ne cueille pas");
        POTIONNISTES.add(p.getUUID());
        h.assertTrue(Service.executer(p, "fabriquer", a).ok(), "Le potionniste fabrique");
        h.assertTrue(Recolte.cueillir(p, h.absolutePos(plante), mure, ItemStack.EMPTY), "Le potionniste cueille");
        h.assertTrue(h.getBlockState(plante).getValue(PlantBlock.AGE) == 0, "La plante repart de zéro");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void refusSansPerte(GameTestHelper h) {
        ServerPlayer p = joueur(h, true);
        StationBlockEntity s = poser(h, "etabli_alchimique");
        donner(p, "minecraft:glass_bottle", 10);
        donner(p, "citizenalchemy:herbe_medicinale", 20);
        h.assertFalse(Service.fabriquer(p, "elixir_guerison", "", 1, false).ok(), "Il manque le miel");
        donner(p, "minecraft:honey_bottle", 10);
        h.assertFalse(Service.fabriquer(p, "elixir_dragon", "", 1, false).ok(), "Recette inconnue");
        h.assertFalse(Service.fabriquer(p, "elixir_guerison", "", 6, false).ok(), "Lot trop grand pour le rang");
        h.assertFalse(Service.fabriquer(p, "elixir_guerison", "", -1, false).ok(), "Lot négatif");
        h.assertFalse(Service.fabriquer(p, "elixir_guerison", Rules.FORTE, 1, false).ok(), "Variante inconnue");
        h.assertTrue(compte(p, Items.GLASS_BOTTLE) == 10, "Aucun refus ne consomme");
        h.assertTrue(Service.fabriquer(p, "elixir_guerison", "", 1, false).ok(), "Fabrication valide");
        h.assertFalse(Service.fabriquer(p, "elixir_guerison", "", 1, false).ok(), "Équipement occupé");
        h.assertFalse(Service.recuperer(p, s.getBlockPos()).ok(), "Pas encore prêt");
        s.job().fin = 0;
        h.assertTrue(Service.recuperer(p, s.getBlockPos()).ok(), "Récupération");
        h.assertFalse(Service.recuperer(p, s.getBlockPos()).ok(), "Pas de double récupération");
        h.assertTrue(compte(p, Registre.ELIXIR.get()) == 1, "Une seule fiole");
        h.succeed();
    }

    /** L'infusion prend 5 minutes, rend le seau et continue sans le joueur. */
    @GameTest(template = "empty")
    public static void infusionAuChaudron(GameTestHelper h) {
        ServerPlayer p = joueur(h, true);
        StationBlockEntity s = poser(h, "chaudron_alchimique");
        Recipe r = Config.catalogue().recette("infuser_apaisante");
        r.ingredients.forEach((i, n) -> donner(p, i, n));
        h.assertTrue(Service.fabriquer(p, r.id, "", 1, false).ok(), "Infusion lancée");
        h.assertTrue(s.job().fin - s.job().debut == 300 * 20, "Cinq minutes");
        h.assertTrue(compte(p, Items.BUCKET) == 1 && compte(p, Items.WATER_BUCKET) == 0, "Le seau vide est rendu");
        h.assertFalse(s.job().consomme.containsKey("minecraft:water_bucket"), "Pas de second seau si le bloc est cassé");
        s.job().fin = 0;
        h.assertTrue(Service.recuperer(p, s.getBlockPos()).ok(), "Récupération");
        h.assertTrue(compte(p, Donnees.objet("citizenalchemy:infusion_apaisante")) == 3, "Trois infusions");
        h.succeed();
    }

    /** Une fabrication survit à la sauvegarde puis au rechargement du bloc. */
    @GameTest(template = "empty")
    public static void fabricationSauvegardee(GameTestHelper h) {
        ServerPlayer p = joueur(h, true);
        StationBlockEntity s = poser(h, "etabli_alchimique");
        Recipe r = Config.catalogue().recette("antidote");
        r.ingredients.forEach((i, n) -> donner(p, i, n));
        h.assertTrue(Service.fabriquer(p, "antidote", "", 1, false).ok(), "Fabrication");
        CompoundTag tag = s.saveWithoutMetadata(h.getLevel().registryAccess());
        StationBlockEntity copie = new StationBlockEntity(s.getBlockPos(), s.getBlockState());
        copie.loadWithComponents(tag, h.getLevel().registryAccess());
        h.assertTrue(copie.job() != null && copie.job().recette.equals("antidote") && copie.job().fin == s.job().fin
                && copie.job().joueur.equals(p.getStringUUID()), "La fabrication doit être relue à l'identique");
        h.succeed();
    }

    /** Progression et commandes relues à l'identique après un redémarrage. */
    @GameTest(template = "empty")
    public static void progressionSauvegardee(GameTestHelper h) {
        ServerPlayer p = joueur(h, true);
        PlayerData d = Store.joueur(p);
        d.xp = 1234;
        d.savoir("elixir_force").connue = true;
        d.savoir("elixir_force").fabrications = 7;
        Store avant = Store.de(h.getLevel().getServer());
        Store apres = Store.relire(avant.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        PlayerData e = apres.joueur(p.getStringUUID());
        h.assertTrue(e.xp == 1234 && e.savoirs.get("elixir_force").connue && e.fabrications("elixir_force") == 7, "Progression perdue");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void commandePayeeUneSeuleFois(GameTestHelper h) {
        ServerPlayer client = joueur(h, false);
        BOURSES.put(client.getUUID(), 500L);
        h.assertFalse(Service.creerContrat(client, "antidote", 3, 1, 600, 1).ok(), "Pas assez d'écus");
        h.assertTrue(BOURSES.get(client.getUUID()) == 500, "Un refus ne prélève rien");
        h.assertTrue(Service.creerContrat(client, "antidote", 3, 1, 200, 1).ok(), "Commande");
        h.assertTrue(BOURSES.get(client.getUUID()) == 300, "Récompense mise de côté");
        Contracts k = Store.de(h.getLevel().getServer()).contrats();
        Contracts.Contrat c = k.liste.get(k.liste.size() - 1);

        // le joueur fictif joue aussi le potionniste : la commande est rattachée à un autre client
        c.client = UUID.randomUUID().toString();
        POTIONNISTES.add(client.getUUID());
        h.assertTrue(k.accepter(Config.reglages(), c.id, client.getStringUUID(), "Test") == null, "Acceptation");
        Service.donner(client, Donnees.creer(Config.catalogue(), new Contracts.Fiole("antidote", 0, "", "", 1), 1), 5);
        h.assertFalse(Service.livrer(client, c.id).ok(), "Qualité trop basse refusée");
        Service.donner(client, Donnees.creer(Config.catalogue(), new Contracts.Fiole("antidote", 2, "", "", 1), 1), 5);
        h.assertTrue(Service.livrer(client, c.id).ok(), "Livraison");
        h.assertTrue(BOURSES.get(client.getUUID()) == 500, "Payé une fois");
        h.assertTrue(compte(client, Registre.ELIXIR.get()) == 7, "Seules 3 fioles partent");
        h.assertFalse(Service.livrer(client, c.id).ok(), "Pas de seconde livraison");
        h.assertTrue(k.boite(c.client).fioles.stream().mapToInt(f -> f.nombre).sum() == 3, "Le client reçoit 3 fioles");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void potionsAgissent(GameTestHelper h) {
        ServerPlayer p = joueur(h, true);
        p.addEffect(new MobEffectInstance(MobEffects.POISON, 600));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600));
        boire(h, p, "antidote", Quality.NORMALE);
        h.assertFalse(p.hasEffect(MobEffects.POISON), "L'antidote chasse le poison");
        h.assertTrue(p.hasEffect(MobEffects.MOVEMENT_SPEED), "Il garde les effets utiles");
        p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 600));
        boire(h, p, "tisane_camomille", Quality.NORMALE);
        h.assertFalse(p.hasEffect(MobEffects.CONFUSION), "La camomille soigne la nausée");
        float avant = p.getMaxHealth();
        boire(h, p, "potion_vitalite", Quality.NORMALE);
        h.assertTrue(p.getMaxHealth() == avant + 4, "Deux cœurs de plus");
        boire(h, p, "essence_phoenix", Quality.NORMALE);
        h.assertTrue(p.hasEffect(Registre.RENAISSANCE), "Renaissance active");
        // un joueur qui vient d'apparaître ignore les coups : on passe directement par la mort
        p.setHealth(0);
        p.die(p.damageSources().generic());
        h.assertTrue(p.isAlive() && p.getHealth() > 0 && !p.hasEffect(Registre.RENAISSANCE), "Une seule renaissance");
        h.succeed();
    }

    private static void boire(GameTestHelper h, ServerPlayer p, String recette, Quality q) {
        ItemStack s = Donnees.creer(Config.catalogue(), new Contracts.Fiole(recette, q.ordinal(), "", "", 1), 1);
        h.assertTrue(!s.isEmpty(), recette + " introuvable");
        s.getItem().finishUsingItem(s, h.getLevel(), p);
    }

    @GameTest(template = "empty")
    public static void etagereRendTout(GameTestHelper h) {
        h.setBlock(ICI, Registre.ETAGERE.get());
        ShelfBlockEntity e = (ShelfBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(ICI));
        e.setItem(3, new ItemStack(Items.DIAMOND, 12));
        CompoundTag tag = e.saveWithoutMetadata(h.getLevel().registryAccess());
        ShelfBlockEntity copie = new ShelfBlockEntity(e.getBlockPos(), e.getBlockState());
        copie.loadWithComponents(tag, h.getLevel().registryAccess());
        h.assertTrue(copie.getItem(3).is(Items.DIAMOND) && copie.getItem(3).getCount() == 12, "Contenu relu");
        h.setBlock(ICI, Blocks.AIR);
        h.assertItemEntityPresent(Items.DIAMOND, ICI, 2);
        h.succeed();
    }
}
