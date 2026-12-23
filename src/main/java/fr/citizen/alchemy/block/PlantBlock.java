package fr.citizen.alchemy.block;

import com.mojang.serialization.MapCodec;
import fr.citizen.alchemy.server.Config;
import fr.citizen.alchemy.server.Recolte;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Plante alchimique, sauvage ou cultivée. Mûre à l'âge 3 ; la cueillir la fait repartir de zéro. */
public class PlantBlock extends BushBlock {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    private static final VoxelShape FORME = Block.box(3, 0, 3, 13, 13, 13);

    public final String plante;
    private final MapCodec<PlantBlock> codec;

    public PlantBlock(String plante, Properties properties) {
        super(properties);
        this.plante = plante;
        this.codec = simpleCodec(p -> new PlantBlock(plante, p));
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() { return codec; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(AGE); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return FORME; }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        if (plante.equals("champignon_spectral")) return state.isSolidRender(level, pos);
        // plantes de montagne et de neige : la roche leur suffit
        if (state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.STONE) || state.is(Blocks.CALCITE) || state.is(Blocks.GRAVEL)) return true;
        return state.is(BlockTags.DIRT) || state.is(Blocks.FARMLAND) || state.is(BlockTags.SAND) || state.is(BlockTags.TERRACOTTA);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) { return state.getValue(AGE) < 3; }

    /** Un bloc reçoit un tick aléatoire toutes les 68 s en moyenne ; trois étapes mènent à maturité. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        double chance = 68.27 * 3 / (Config.plante(plante).minutesRepousse * 60);
        if (random.nextDouble() < chance) level.setBlock(pos, state.setValue(AGE, Math.min(3, state.getValue(AGE) + 1)), Block.UPDATE_CLIENTS);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(AGE) < 3 || hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer sp) Recolte.cueillir(sp, pos, state, stack);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
