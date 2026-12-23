package fr.citizen.alchemy.server;

import fr.citizen.alchemy.CitizenAlchemy;
import fr.citizen.alchemy.Registre;
import fr.citizen.alchemy.block.PlantBlock;
import fr.citizen.alchemy.block.ShelfBlock;
import fr.citizen.alchemy.block.StationBlock;
import fr.citizen.alchemy.block.StationBlockEntity;
import fr.citizen.alchemy.core.Contracts;
import fr.citizen.alchemy.core.Ingredient;
import fr.citizen.alchemy.core.Recipe;
import fr.citizen.alchemy.core.Rules;
import fr.citizen.alchemy.core.Plantes;
import fr.citizen.alchemy.core.Quality;
import fr.citizen.alchemy.core.Settings;
import fr.citizen.alchemy.core.Texte;
import fr.citizen.alchemy.item.Donnees;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.BasicItemListing;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.brewing.PlayerBrewedPotionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.village.WandererTradesEvent;

import java.util.List;

/** Le métier dans le monde : pose et casse, butin, marchands, commandes expirées, plantes sauvages. */
public final class WorldEvents {
    private WorldEvents() {}

    /** Seul un potionniste installe un laboratoire ou plante ses graines. */
    @SubscribeEvent
    public static void pose(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && duMod(e.getPlacedBlock().getBlock()) && !JobCheck.exiger(p)) e.setCanceled(true);
    }

    private static boolean duMod(Block b) { return BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals(CitizenAlchemy.MOD_ID); }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void casse(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level)) return;
        Block b = e.getState().getBlock();
        if (b instanceof StationBlock || b instanceof ShelfBlock) {
            if (!JobCheck.exiger(p)) {
                e.setCanceled(true);
            } else if (level.getBlockEntity(e.getPos()) instanceof StationBlockEntity s && s.job() != null
                    && !s.job().joueur.equals(p.getStringUUID()) && !p.hasPermissions(2)) {
                Service.dire(p, "Une fabrication de " + s.job().joueurNom + " est en cours ici.");
                e.setCanceled(true);
            }
        }
    }

    /** Après les protections de terrain : rien ne tombe si la casse est refusée. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void casseConfirmee(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || p.isCreative() || !(e.getLevel() instanceof ServerLevel level)) return;
        Block b = e.getState().getBlock();
        if (b instanceof PlantBlock plante) {
            if (!JobCheck.potionniste(p)) return;
            if (e.getState().getValue(PlantBlock.AGE) == 3) Recolte.cueillir(p, e.getPos(), e.getState(), p.getMainHandItem());
            else if (!Plantes.de(plante.plante).graine().isEmpty()) Block.popResource(level, e.getPos(), Donnees.ingredient(Texte.id(Plantes.de(plante.plante).graine()), 1, 0));
        } else if (b == Blocks.AMETHYST_CLUSTER && JobCheck.potionniste(p) && level.getRandom().nextDouble() < Config.reglages().chanceCristalAmethyste) {
            Block.popResource(level, e.getPos(), Donnees.ingredient(Texte.id("cristal_arcanique"), 1, 0));
        }
    }

    @SubscribeEvent
    public static void butin(LivingDropsEvent e) {
        if (!Config.reglages().actif("butin") || !(e.getSource().getEntity() instanceof Player) || !(e.getEntity().level() instanceof ServerLevel level)) return;
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType()).toString();
        double mult = Store.de(level.getServer()).evenement() ? Config.reglages().multiplicateurEvenement : 1;
        for (Ingredient i : Config.catalogue().ingredients()) {
            Double chance = i.butin.get(id);
            if (chance == null || level.getRandom().nextDouble() >= chance * mult) continue;
            ItemStack s = Donnees.ingredient(i.item, 1, 0);
            if (!s.isEmpty()) e.getDrops().add(new ItemEntity(level, e.getEntity().getX(), e.getEntity().getY() + 0.5, e.getEntity().getZ(), s));
        }
    }

    @SubscribeEvent
    public static void coffres(LootTableLoadEvent e) {
        Settings s = Config.reglages();
        if (!s.actif("butin") || !s.coffresDonjon.contains(e.getName().toString())) return;
        ajouter(e, "parchemin", Registre.PARCHEMIN.get(), s.chanceParcheminDonjon);
        for (Ingredient i : Config.catalogue().ingredients()) {
            Item item = i.donjon > 0 ? Donnees.objet(i.item) : null;
            if (item != null) ajouter(e, i.item.replace(':', '_'), item, i.donjon);
        }
    }

    private static void ajouter(LootTableLoadEvent e, String nom, Item item, double chance) {
        if (chance <= 0) return;
        e.getTable().addPool(LootPool.lootPool().name("citizenalchemy_" + nom).setRolls(ConstantValue.exactly(1))
                .when(LootItemRandomChanceCondition.randomChance((float) Math.min(1, chance)))
                .add(LootItem.lootTableItem(item)).build());
    }

    @SubscribeEvent
    public static void marchand(WandererTradesEvent e) {
        e.getRareTrades().add(new BasicItemListing(24, new ItemStack(Registre.PARCHEMIN.get()), 1, 10, 0.05F));
    }

    /** L'alambic vanilla ne change pas : ses potions comptent seulement dans les statistiques du potionniste. */
    @SubscribeEvent
    public static void alambicVanilla(PlayerBrewedPotionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && JobCheck.potionniste(p)) Store.joueur(p).compter("potions_vanilla", 1);
    }

    @SubscribeEvent
    public static void connexion(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Contracts.Boite b = Service.contrats(p).boites.get(p.getStringUUID());
        if (b != null && !b.vide()) Service.dire(p, "Des écus ou des fioles t'attendent : /alchemy contrats puis « Retirer ».");
    }

    @SubscribeEvent
    public static void deconnexion(PlayerEvent.PlayerLoggedOutEvent e) { Service.oublier(e.getEntity().getUUID()); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        MinecraftServer serveur = e.getServer();
        int t = serveur.getTickCount();
        Settings s = Config.reglages();
        if (t % 20 == 0) Store.de(serveur).rappels(serveur);
        if (t % 600 == 300) commandes(serveur, s);
        if (t % (s.semisSecondes * 20) == 0 && s.actif("semisNaturel")) {
            for (ServerPlayer p : serveur.getPlayerList().getPlayers()) {
                if (p.level().dimension() != Level.OVERWORLD || !JobCheck.potionniste(p)) continue;
                ServerLevel level = p.serverLevel();
                if (level.getSharedSpawnPos().closerThan(p.blockPosition(), s.semisDistanceSpawn)) continue;
                Recolte.semer(level, p.blockPosition(), 16, 64, 6, false);
            }
        }
    }

    private static void commandes(MinecraftServer serveur, Settings s) {
        Contracts k = Store.de(serveur).contrats();
        long now = System.currentTimeMillis();
        for (Contracts.Contrat c : k.expirer(s, now)) {
            Service.prevenir(serveur, c.client, "Ta commande n° " + c.id + " a expiré : tes écus sont à retirer.");
            Service.prevenir(serveur, c.potionniste, "La commande n° " + c.id + " a expiré : tes fioles sont à retirer.");
        }
        if (s.contratRoyalHeures <= 0 || !s.actif("contrats") || now - k.dernierRoyal < s.contratRoyalHeures * 3_600_000L) return;
        List<Recipe> l = Config.catalogue().recettes().stream().filter(r -> r.potion() && !r.secrete).toList();
        if (l.isEmpty()) return;
        Recipe r = l.get(serveur.overworld().getRandom().nextInt(l.size()));
        int n = 4 + serveur.overworld().getRandom().nextInt(9);
        royal(serveur, r, n, Math.max(1, Math.round(n * Rules.valeur(s, r, Quality.NORMALE) * s.contratRoyalMultiplicateur)), 3);
    }

    static Contracts.Contrat royal(MinecraftServer serveur, Recipe r, int quantite, long recompense, int jours) {
        Contracts k = Store.de(serveur).contrats();
        k.dernierRoyal = System.currentTimeMillis();
        Contracts.Contrat c = k.creer("", "Le Royaume", r, quantite, 1, recompense, jours, System.currentTimeMillis());
        Service.annoncer(serveur, "Commande du Royaume : " + quantite + " x " + r.nom + " pour " + recompense + " écus.");
        return c;
    }
}
