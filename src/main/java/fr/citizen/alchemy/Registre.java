package fr.citizen.alchemy;

import fr.citizen.alchemy.block.PlantBlock;
import fr.citizen.alchemy.block.ShelfBlock;
import fr.citizen.alchemy.block.ShelfBlockEntity;
import fr.citizen.alchemy.block.StationBlock;
import fr.citizen.alchemy.block.StationBlockEntity;
import fr.citizen.alchemy.core.Plantes;
import fr.citizen.alchemy.item.AlchemyEffect;
import fr.citizen.alchemy.item.ElixirItem;
import fr.citizen.alchemy.item.GrimoireItem;
import fr.citizen.alchemy.item.IngredientItem;
import fr.citizen.alchemy.item.ScrollItem;
import fr.citizen.alchemy.item.UnstablePotionItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Blocs, objets et effets du mod. */
public final class Registre {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CitizenAlchemy.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CitizenAlchemy.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CitizenAlchemy.MOD_ID);
    public static final DeferredRegister<MobEffect> EFFETS = DeferredRegister.create(Registries.MOB_EFFECT, CitizenAlchemy.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> ONGLETS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CitizenAlchemy.MOD_ID);

    public static final Map<String, DeferredBlock<StationBlock>> STATIONS = new LinkedHashMap<>();
    public static final Map<String, DeferredBlock<PlantBlock>> PLANTES = new LinkedHashMap<>();

    static {
        station("etabli_alchimique", MapColor.WOOD, SoundType.WOOD, 0);
        station("chaudron_alchimique", MapColor.METAL, SoundType.METAL, 9);
        station("alambic_avance", MapColor.GOLD, SoundType.METAL, 9);
        station("sechoir", MapColor.WOOD, SoundType.WOOD, 0);
        station("distillateur", MapColor.COLOR_ORANGE, SoundType.COPPER, 7);
        station("table_recherche", MapColor.WOOD, SoundType.WOOD, 0);
        for (Plantes.Espece e : Plantes.TOUTES) plante(e.id(), e.lumiere());
    }

    public static final DeferredBlock<ShelfBlock> ETAGERE = BLOCKS.register("etagere_alchimique",
            () -> new ShelfBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).noOcclusion()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StationBlockEntity>> STATION_BE =
            BLOCK_ENTITIES.register("station", () -> BlockEntityType.Builder.of(StationBlockEntity::new,
                    STATIONS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShelfBlockEntity>> ETAGERE_BE =
            BLOCK_ENTITIES.register("etagere", () -> BlockEntityType.Builder.of(ShelfBlockEntity::new, ETAGERE.get()).build(null));

    // ---------------------------------------------------------------- objets
    static {
        for (var e : STATIONS.entrySet()) ITEMS.register(e.getKey(), () -> new BlockItem(e.getValue().get(), new Item.Properties()));
        ITEMS.register("etagere_alchimique", () -> new BlockItem(ETAGERE.get(), new Item.Properties()));

        for (Plantes.Espece e : Plantes.TOUTES) {
            Rarity r = e.facilite() >= 4 ? Rarity.COMMON : e.facilite() >= 2 ? Rarity.UNCOMMON : Rarity.RARE;
            ITEMS.register(e.produit(), () -> new IngredientItem(new Item.Properties().rarity(r), e.facilite()));
            if (!e.graine().isEmpty()) ITEMS.register(e.graine(), () -> new ItemNameBlockItem(PLANTES.get(e.id()).get(), new Item.Properties()));
        }
        ingredient("cristal_arcanique", Rarity.UNCOMMON);
        ingredient("ecaille_de_basilic", Rarity.UNCOMMON);
        ingredient("poudre_de_titan", Rarity.RARE);
        ingredient("larme_de_phoenix", Rarity.EPIC);
        ingredient("essence_de_dragon", Rarity.EPIC);
        ingredient("herbe_sechee", Rarity.COMMON);
        ingredient("petales_lunaires", Rarity.COMMON);
        ingredient("racine_sechee", Rarity.COMMON);
        for (String i : List.of("apaisante", "purifiante", "cicatrisante", "fortifiante", "fraiche", "nocturne"))
            ingredient("infusion_" + i, Rarity.COMMON);
        ingredient("essence_vitale", Rarity.COMMON);
        ingredient("essence_ardente", Rarity.COMMON);
        ingredient("essence_lunaire", Rarity.COMMON);
        ingredient("essence_d_ombre", Rarity.UNCOMMON);

    }

    public static final DeferredItem<Item> SERPE_FER = ITEMS.register("serpe_fer", () -> new Item(new Item.Properties().durability(180)));
    public static final DeferredItem<Item> SERPE_DOREE = ITEMS.register("serpe_doree", () -> new Item(new Item.Properties().durability(320).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> KIT_2 = ITEMS.register("kit_niveau_2", () -> new IngredientItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> KIT_3 = ITEMS.register("kit_niveau_3", () -> new IngredientItem(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> NOTES = ITEMS.register("notes_de_recherche", () -> new IngredientItem(new Item.Properties()));
    public static final DeferredItem<Item> PARCHEMIN = ITEMS.register("parchemin_recette", () -> new ScrollItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> GRIMOIRE = ITEMS.register("grimoire", () -> new GrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> ELIXIR = ITEMS.register("elixir", () -> new ElixirItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> INSTABLE = ITEMS.register("potion_instable", () -> new UnstablePotionItem(new Item.Properties().stacksTo(16)));

    // ---------------------------------------------------------------- effets
    public static final DeferredHolder<MobEffect, MobEffect> VITALITE = EFFETS.register("vitalite",
            () -> new AlchemyEffect(MobEffectCategory.BENEFICIAL, 0xD8455A)
                    .addAttributeModifier(Attributes.MAX_HEALTH, CitizenAlchemy.id("vitalite"), 4.0, AttributeModifier.Operation.ADD_VALUE));
    public static final DeferredHolder<MobEffect, MobEffect> PRECISION = EFFETS.register("precision",
            () -> new AlchemyEffect(MobEffectCategory.BENEFICIAL, 0xE8C14A));
    public static final DeferredHolder<MobEffect, MobEffect> OMBRE = EFFETS.register("ombre",
            () -> new AlchemyEffect(MobEffectCategory.BENEFICIAL, 0x2B2140));
    public static final DeferredHolder<MobEffect, MobEffect> SANG_DE_TITAN = EFFETS.register("sang_de_titan",
            () -> new AlchemyEffect(MobEffectCategory.BENEFICIAL, 0x8E1F1F)
                    .addAttributeModifier(Attributes.SCALE, CitizenAlchemy.id("titan_taille"), 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
                    .addAttributeModifier(Attributes.ARMOR, CitizenAlchemy.id("titan_armure"), 4.0, AttributeModifier.Operation.ADD_VALUE)
                    .addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, CitizenAlchemy.id("titan_recul"), 0.4, AttributeModifier.Operation.ADD_VALUE)
                    .addAttributeModifier(Attributes.ATTACK_DAMAGE, CitizenAlchemy.id("titan_degats"), 2.0, AttributeModifier.Operation.ADD_VALUE));
    public static final DeferredHolder<MobEffect, MobEffect> LARMES_DE_LUNE = EFFETS.register("larmes_de_lune",
            () -> new AlchemyEffect(MobEffectCategory.BENEFICIAL, 0xA9C8F5).chaque(60, (entite, niveau) -> {
                if (entite.level().isNight() && entite.getHealth() < entite.getMaxHealth()) entite.heal(1.0F + niveau);
            }));
    public static final DeferredHolder<MobEffect, MobEffect> RENAISSANCE = EFFETS.register("renaissance",
            () -> new AlchemyEffect(MobEffectCategory.BENEFICIAL, 0xFF8A1F));
    public static final DeferredHolder<MobEffect, MobEffect> SOUFFLE_DU_DRAGON = EFFETS.register("souffle_du_dragon",
            () -> new AlchemyEffect(MobEffectCategory.BENEFICIAL, 0x9B2FD1));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ONGLET = ONGLETS.register("principal", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.citizenalchemy"))
            .icon(() -> new ItemStack(GRIMOIRE.get()))
            .displayItems((params, out) -> ITEMS.getEntries().forEach(i -> { if (i.get() != ELIXIR.get()) out.accept(i.get()); }))
            .build());

    private Registre() {}

    private static void station(String id, MapColor color, SoundType son, int lumiere) {
        STATIONS.put(id, BLOCKS.register(id, () -> new StationBlock(id, BlockBehaviour.Properties.of()
                .mapColor(color).strength(2.5F).sound(son).noOcclusion().pushReaction(PushReaction.BLOCK)
                .lightLevel(s -> s.getValue(StationBlock.ACTIF) ? lumiere : 0))));
    }

    private static void plante(String id, int lumiere) {
        PLANTES.put(id, BLOCKS.register("plante_" + id, () -> new PlantBlock(id, BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT).noCollission().instabreak().randomTicks().sound(SoundType.GRASS).noLootTable()
                .pushReaction(PushReaction.DESTROY).lightLevel(s -> s.getValue(PlantBlock.AGE) == 3 ? lumiere : 0))));
    }

    private static void ingredient(String id, Rarity rarete) { ITEMS.register(id, () -> new IngredientItem(new Item.Properties().rarity(rarete))); }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        EFFETS.register(bus);
        ONGLETS.register(bus);
    }
}
