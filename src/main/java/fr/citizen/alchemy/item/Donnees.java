package fr.citizen.alchemy.item;

import fr.citizen.alchemy.Registre;
import fr.citizen.alchemy.core.Catalog;
import fr.citizen.alchemy.core.Contracts.Fiole;
import fr.citizen.alchemy.core.Quality;
import fr.citizen.alchemy.core.Recipe;
import fr.citizen.alchemy.core.Rules;
import fr.citizen.alchemy.core.Texte;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Lecture et écriture des données portées par les objets du mod. */
public final class Donnees {
    private Donnees() {}

    public static Item objet(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.ITEM.containsKey(rl) ? BuiltInRegistries.ITEM.get(rl) : null;
    }

    public static String idDe(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(); }

    private static CompoundTag lire(ItemStack stack) {
        CustomData d = stack.get(DataComponents.CUSTOM_DATA);
        return d == null ? new CompoundTag() : d.copyTag();
    }

    // ---------------------------------------------------------------- ingrédients : 0 ordinaire, 1 belle, 2 parfaite

    public static int purete(ItemStack stack) {
        return stack.getItem() instanceof IngredientItem ? Math.max(0, Math.min(2, lire(stack).getInt("purete"))) : 0;
    }

    public static ItemStack ingredient(String id, int nombre, int purete) {
        Item item = objet(id);
        if (item == null) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item, nombre);
        if (purete > 0 && item instanceof IngredientItem) {
            CompoundTag tag = new CompoundTag();
            tag.putInt("purete", Math.min(2, purete));
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        return stack;
    }

    // ---------------------------------------------------------------- fioles

    public static Fiole fiole(ItemStack stack) {
        if (!stack.is(Registre.ELIXIR.get())) return null;
        CompoundTag t = lire(stack);
        String recette = t.getString("recette");
        return recette.isEmpty() ? null : new Fiole(recette, Quality.of(t.getInt("qualite")).ordinal(), t.getString("variante"), t.getString("auteur"), stack.getCount());
    }

    public static Component nomEffet(Recipe.Effet e) {
        Optional<Holder.Reference<MobEffect>> h = effet(e.effet);
        MutableComponent c = h.isPresent() ? h.get().value().getDisplayName().copy() : Component.literal(e.effet);
        if (e.niveau > 1) c.append(" ").append(Component.translatable("enchantment.level." + e.niveau));
        if (e.secondes > 0) c.append(" (" + Texte.duree(e.secondes) + ")");
        return c;
    }

    /** « Guérit : Poison, Nausée » */
    public static Component guerit(Recipe r) {
        MutableComponent c = Component.literal("Guérit : ");
        for (int i = 0; i < r.soigne.size(); i++) {
            if (i > 0) c.append(", ");
            String id = r.soigne.get(i);
            c.append(effet(id).map(h -> h.value().getDisplayName()).orElseGet(() -> Component.literal(id)));
        }
        return c;
    }

    public static Optional<Holder.Reference<MobEffect>> effet(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Optional.empty() : BuiltInRegistries.MOB_EFFECT.getHolder(rl);
    }

    public static ItemStack creer(Catalog c, Fiole f, int nombre) {
        Recipe r = c.recetteBrute(f.recette);
        if (r == null || !r.potion()) return ItemStack.EMPTY;
        Quality q = Quality.of(f.qualite);
        ItemStack stack = new ItemStack(Registre.ELIXIR.get(), nombre);
        CompoundTag t = new CompoundTag();
        t.putString("recette", r.id);
        t.putInt("qualite", q.ordinal());
        if (!f.variante.isEmpty()) t.putString("variante", f.variante);
        if (!f.auteur.isEmpty()) t.putString("auteur", f.auteur);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        String suffixe = f.variante.equals(Rules.FORTE) ? " concentrée" : f.variante.equals(Rules.LONGUE) ? " prolongée" : "";
        stack.set(DataComponents.ITEM_NAME, Component.literal(r.nom + (suffixe.isEmpty() ? "" : " (version" + suffixe + ")")));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(r.icone));
        stack.set(DataComponents.RARITY, r.rarete >= 4 ? Rarity.EPIC : r.rarete >= 2 ? Rarity.RARE : r.rarete == 1 ? Rarity.UNCOMMON : Rarity.COMMON);
        if (q == Quality.LEGENDAIRE) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);

        List<Component> l = new ArrayList<>();
        l.add(ligne("Qualité : ", ChatFormatting.GRAY).append(Component.literal(q.nom).withStyle(s -> s.withColor(q.couleur & 0xFFFFFF))));
        for (Recipe.Effet e : Rules.effets(c.reglages, r, q, f.variante))
            l.add(Component.empty().withStyle(s -> s.withItalic(false).withColor(ChatFormatting.BLUE)).append(nomEffet(e)));
        if (!r.soigne.isEmpty()) l.add(Component.empty().withStyle(s -> s.withItalic(false).withColor(ChatFormatting.DARK_GREEN)).append(guerit(r)));
        if (r.purifie) l.add(ligne("Chasse les effets néfastes", ChatFormatting.BLUE));
        l.add(Component.literal(r.description).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        l.add(ligne("Rareté : " + Catalog.RARETES.get(r.rarete), ChatFormatting.GRAY));
        l.add(ligne("Valeur : " + Rules.valeur(c.reglages, r, q) + " écus", ChatFormatting.GOLD));
        if (!f.auteur.isEmpty()) l.add(ligne("Préparée par " + f.auteur, ChatFormatting.GRAY));
        stack.set(DataComponents.LORE, new ItemLore(l));
        return stack;
    }

    private static MutableComponent ligne(String texte, ChatFormatting couleur) {
        return Component.literal(texte).withStyle(s -> s.withItalic(false).withColor(couleur));
    }

    // ---------------------------------------------------------------- parchemins

    public static String recetteDuParchemin(ItemStack stack) { return lire(stack).getString("recette"); }

    public static ItemStack parchemin(Recipe r) {
        ItemStack stack = new ItemStack(Registre.PARCHEMIN.get());
        CompoundTag t = new CompoundTag();
        t.putString("recette", r.id);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        stack.set(DataComponents.LORE, new ItemLore(List.of(ligne("Recette : " + r.nom, ChatFormatting.GOLD))));
        return stack;
    }
}
