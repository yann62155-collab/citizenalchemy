package fr.citizen.alchemy.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Résultat d'une expérience mal tournée : un effet bref tiré au sort, jamais mortel. */
public class UnstablePotionItem extends ElixirItem {
    public UnstablePotionItem(Properties properties) { super(properties); }

    @Override
    protected void boire(ItemStack stack, LivingEntity entity) {
        List<Holder<MobEffect>> possibles = List.of(MobEffects.CONFUSION, MobEffects.MOVEMENT_SLOWDOWN, MobEffects.LEVITATION,
                MobEffects.GLOWING, MobEffects.MOVEMENT_SPEED, MobEffects.JUMP, MobEffects.REGENERATION, MobEffects.LUCK);
        entity.addEffect(new MobEffectInstance(possibles.get(entity.getRandom().nextInt(possibles.size())), 200, 0));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }
}
