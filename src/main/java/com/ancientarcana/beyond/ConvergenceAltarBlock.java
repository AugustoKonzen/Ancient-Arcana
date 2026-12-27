package com.ancientarcana.beyond;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Controls the ritual of convergence and the portal it leaves. It may be turned to any side. {@link RiftData} keeps everything else. */
public final class ConvergenceAltarBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 4, 16), box(2, 4, 2, 14, 11, 14), box(0, 11, 0, 16, 15, 16));

    public ConvergenceAltarBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(ConvergenceStoneBlock.BOUND, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, ConvergenceStoneBlock.BOUND); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection()); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) { return false; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ConvergenceAltarBlockEntity(pos, state); }

    /** The Catalyst goes in and out like the Cores of the pedestals. An empty hand while sneaking begins the ritual. */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ConvergenceAltarBlockEntity altar)) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        boolean catalyst = altar.accepts(stack);
        if (!catalyst && (hand == InteractionHand.OFF_HAND || !stack.isEmpty() || altar.accepts(player.getOffhandItem()) && !player.isSecondaryUseActive())) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            RiftData data = RiftData.get(server.getServer());
            RiftData.AltarState now = data.state(server, pos);
            boolean linked = now == RiftData.AltarState.ACTIVE || now == RiftData.AltarState.DORMANT;
            if (now == RiftData.AltarState.RITUAL) data.touchAltar(server, pos, player).tell(server, player);
            else if (!altar.item().isEmpty() && !catalyst && !player.isSecondaryUseActive()) OfferingBlock.take(server, altar, player, hand);
            else if (catalyst && altar.item().isEmpty() && !linked) OfferingBlock.insert(server, altar, player, stack);
            else if (!catalyst || linked) data.touchAltar(server, pos, player).tell(server, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock())) OfferingBlock.drop(level, pos);
        super.onRemove(state, level, pos, next, moved);
        ConvergenceParts.removed(state, level, pos, next);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.6, pos.getZ() + 0.5, random.nextDouble() - 0.5, -0.6, random.nextDouble() - 0.5);
    }
}
