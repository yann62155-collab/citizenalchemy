package fr.citizen.alchemy.item;

import fr.citizen.alchemy.core.Contracts.Fiole;
import fr.citizen.alchemy.core.Quality;
import fr.citizen.alchemy.core.Recipe;
import fr.citizen.alchemy.core.Rules;
import fr.citizen.alchemy.server.Config;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/** Fiole buvable. Les effets sont relus dans les recettes du serveur au moment de boire. */
public class ElixirItem extends Item {
    public ElixirItem(Properties properties) { super(properties); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) { return 32; }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide) boire(stack, entity);
        return rendreFiole(stack, entity);
    }

    protected void boire(ItemStack stack, LivingEntity entity) {
        Fiole f = Donnees.fiole(stack);
        Recipe r = f == null ? null : Config.catalogue().recetteBrute(f.recette);
        if (r == null) return;
        if (r.purifie) purifier(entity);
        for (String s : r.soigne) Donnees.effet(s).ifPresent(entity::removeEffect);
        for (Recipe.Effet e : Rules.effets(Config.reglages(), r, Quality.of(f.qualite), f.variante)) {
            Donnees.effet(e.effet).ifPresent(h -> {
                if (h.value().isInstantenous()) h.value().applyInstantenousEffect(entity, entity, entity, e.niveau - 1, 1.0);
                else entity.addEffect(new MobEffectInstance(h, Math.max(1, e.secondes) * 20, e.niveau - 1));
            });
        }
    }

    private static void purifier(LivingEntity entity) {
        for (MobEffectInstance i : List.copyOf(entity.getActiveEffects()))
            if (i.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) entity.removeEffect(i.getEffect());
    }

    private static ItemStack rendreFiole(ItemStack stack, LivingEntity entity) {
        if (entity instanceof Player p) {
            stack.consume(1, p);
            if (p.hasInfiniteMaterials()) return stack;
            if (stack.isEmpty()) return new ItemStack(Items.GLASS_BOTTLE);
            ItemStack vide = new ItemStack(Items.GLASS_BOTTLE);
            if (!p.getInventory().add(vide)) p.drop(vide, false);
        } else {
            stack.shrink(1);
        }
        return stack;
    }
}
