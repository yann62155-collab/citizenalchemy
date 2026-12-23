package fr.citizen.alchemy.item;

import fr.citizen.alchemy.server.Service;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class GrimoireItem extends IngredientItem {
    public GrimoireItem(Properties properties) { super(properties); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) Service.ouvrir(sp, "grimoire");
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
