package com.ancientarcana.block;

import com.ancientarcana.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** A stone coffin two blocks long, placed and broken as one. The head keeps the block entity; the lid slides when touched. */
public class SarcophagusBlock extends BaseEntityBlock {
    /** From the head to the feet, for both halves. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty HEAD = BooleanProperty.create("head"), OPEN = BlockStateProperties.OPEN;
    private static final VoxelShape NORTH_SHAPE = box(1, 0, 0, 15, 14, 15), SOUTH_SHAPE = box(1, 0, 1, 15, 14, 16), WEST_SHAPE = box(0, 0, 1, 15, 14, 15), EAST_SHAPE = box(1, 0, 1, 16, 14, 15);

    public SarcophagusBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HEAD, true).setValue(OPEN, false));
    }

    // ------------------------------------------------------------------ halves

    private static Direction otherHalf(BlockState state) { return state.getValue(HEAD) ? state.getValue(FACING) : state.getValue(FACING).getOpposite(); }

    private static boolean isPair(BlockState state, BlockState other) {
        return other.is(state.getBlock()) && other.getValue(FACING) == state.getValue(FACING) && other.getValue(HEAD) != state.getValue(HEAD);
    }

    /** The head goes where the player points, the feet away from the player. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection());
        BlockPos feet = context.getClickedPos().relative(otherHalf(state));
        boolean free = level.getBlockState(feet).canBeReplaced(context) && level.getWorldBorder().isWithinBounds(feet) && level.isUnobstructed(state.cycle(HEAD), feet, CollisionContext.empty());
        return free ? state : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) level.setBlockAndUpdate(pos.relative(otherHalf(state)), state.cycle(HEAD));
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction != otherHalf(state)) return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
        if (!isPair(state, neighbor)) return Blocks.AIR.defaultBlockState();
        return state.getValue(HEAD) ? state : state.setValue(OPEN, neighbor.getValue(OPEN));
    }

    /** In creative the head must go first and silently, or breaking the feet would drop the whole. */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && !state.getValue(HEAD)) {
            BlockPos head = pos.relative(otherHalf(state));
            BlockState headState = level.getBlockState(head);
            if (isPair(state, headState)) {
                level.setBlock(head, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, head, Block.getId(headState));
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    // ------------------------------------------------------------------ lid

    /** @param head place of the head half; nothing happens if there is none */
    public static void setOpen(Level level, BlockPos head, boolean open) {
        BlockState state = level.getBlockState(head);
        if (!(state.getBlock() instanceof SarcophagusBlock) || !state.getValue(HEAD) || state.getValue(OPEN) == open) return;
        level.setBlockAndUpdate(head, state.setValue(OPEN, open));
        level.playSound(null, head, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1.2f, 0.5f);
        level.playSound(null, head, open ? SoundEvents.DEEPSLATE_BREAK : SoundEvents.DEEPSLATE_PLACE, SoundSource.BLOCKS, 1, 0.5f);
    }

    @Override
    public final InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos head = state.getValue(HEAD) ? pos : pos.relative(otherHalf(state));
        BlockState headState = level.getBlockState(head);
        return headState.is(this) ? touch(headState, level, head, player, hand) : InteractionResult.PASS;
    }

    protected InteractionResult touch(BlockState state, Level level, BlockPos head, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && !(server.getBlockEntity(head) instanceof SarcophagusBlockEntity entity && entity.disturb(server))) setOpen(level, head, !state.getValue(OPEN));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // ------------------------------------------------------------------ block

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, HEAD, OPEN); }
    @Override public BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override public BlockState mirror(BlockState state, Mirror mirror) { return state.setValue(FACING, mirror.mirror(state.getValue(FACING))); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) { return false; }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (otherHalf(state)) {
            case NORTH -> NORTH_SHAPE;
            case SOUTH -> SOUTH_SHAPE;
            case WEST -> WEST_SHAPE;
            default -> EAST_SHAPE;
        };
    }

    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return state.getValue(HEAD) ? new SarcophagusBlockEntity(pos, state) : null; }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlocks.SARCOPHAGUS_ENTITY.get(), level.isClientSide ? SarcophagusBlockEntity::animate : SarcophagusBlockEntity::watch);
    }
}
