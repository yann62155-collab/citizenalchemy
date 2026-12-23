package fr.citizen.alchemy.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class IngredientItem extends Item {
    private final int facilite;

    public IngredientItem(Properties properties) { this(properties, 0); }

    /** @param facilite facilité de préparation d'une plante, de 1 à 5 ; 0 pour les autres objets */
    public IngredientItem(Properties properties, int facilite) {
        super(properties);
        this.facilite = facilite;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        if (facilite > 0) {
            tooltip.add(Component.translatable(getDescriptionId() + ".bienfait").withStyle(ChatFormatting.GREEN));
            tooltip.add(Component.translatable("tooltip.citizenalchemy.facilite", Component.translatable("tooltip.citizenalchemy.facilite." + facilite))
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
        int p = Donnees.purete(stack);
        if (p > 0) tooltip.add(Component.translatable("tooltip.citizenalchemy.purete." + p).withStyle(p == 2 ? ChatFormatting.GOLD : ChatFormatting.AQUA));
    }

    @Override
    public boolean isFoil(ItemStack stack) { return super.isFoil(stack) || Donnees.purete(stack) == 2; }
}
