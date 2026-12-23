package fr.citizen.alchemy.block;

import fr.citizen.alchemy.CitizenAlchemy;
import fr.citizen.alchemy.Registre;
import fr.citizen.alchemy.core.Catalog;
import fr.citizen.alchemy.core.Job;
import fr.citizen.alchemy.item.Donnees;
import fr.citizen.alchemy.server.Service;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Garde la fabrication en cours. Rien ne tourne en continu : l'heure de fin suffit. */
public class StationBlockEntity extends BlockEntity {
    private Job job;

    public StationBlockEntity(BlockPos pos, BlockState state) { super(Registre.STATION_BE.get(), pos, state); }

    public String type() { return getBlockState().getBlock() instanceof StationBlock b ? b.type : ""; }
    public int niveau() { return getBlockState().getValue(StationBlock.NIVEAU); }
    public Job job() { return job; }

    public void definirJob(Job j) {
        job = j;
        setChanged();
        if (level != null) level.setBlock(worldPosition, getBlockState().setValue(StationBlock.ACTIF, j != null), Block.UPDATE_ALL);
    }

    /** Bloc détruit : le résultat s'il est prêt, sinon les ingrédients. */
    void lacherContenu() {
        if (job == null || level == null || level.isClientSide) return;
        Job j = job;
        job = null;
        if (j.pret(level.getGameTime())) {
            for (ItemStack s : Service.produits(j)) Block.popResource(level, worldPosition, s);
        } else {
            j.consomme.forEach((id, n) -> {
                for (int reste = n; reste > 0; ) {
                    ItemStack s = Donnees.ingredient(id, 1, 0);
                    if (s.isEmpty()) return;
                    s.setCount(Math.min(reste, s.getMaxStackSize()));
                    reste -= s.getCount();
                    Block.popResource(level, worldPosition, s);
                }
            });
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (job != null) tag.putString("fabrication", Catalog.COMPACT.toJson(job));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        job = null;
        if (!tag.contains("fabrication")) return;
        try {
            job = Catalog.COMPACT.fromJson(tag.getString("fabrication"), Job.class);
        } catch (RuntimeException e) {
            CitizenAlchemy.LOGGER.error("Fabrication illisible en {}", worldPosition, e);
        }
    }
}
