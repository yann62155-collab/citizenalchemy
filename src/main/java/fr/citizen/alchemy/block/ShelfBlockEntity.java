package fr.citizen.alchemy.block;

import fr.citizen.alchemy.Registre;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class ShelfBlockEntity extends BaseContainerBlockEntity {
    private NonNullList<ItemStack> items = NonNullList.withSize(54, ItemStack.EMPTY);

    public ShelfBlockEntity(BlockPos pos, BlockState state) { super(Registre.ETAGERE_BE.get(), pos, state); }

    @Override
    protected Component getDefaultName() { return Component.translatable("block.citizenalchemy.etagere_alchimique"); }

    @Override
    protected NonNullList<ItemStack> getItems() { return items; }

    @Override
    protected void setItems(NonNullList<ItemStack> items) { this.items = items; }

    @Override
    public int getContainerSize() { return 54; }

    /** Les entonnoirs ne remplissent pas les cases que le niveau actuel ne montre pas. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) { return slot < rangees() * 9; }

    private int rangees() {
        return switch (getBlockState().getValue(StationBlock.NIVEAU)) {
            case 1 -> 3;
            case 2 -> 5;
            default -> 6;
        };
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        int r = rangees();
        return new ChestMenu(r == 3 ? MenuType.GENERIC_9x3 : r == 5 ? MenuType.GENERIC_9x5 : MenuType.GENERIC_9x6, id, inventory, this, r);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(54, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
    }
}
