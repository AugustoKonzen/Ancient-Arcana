package com.ancientarcana.block;

import com.ancientarcana.network.Network;
import com.ancientarcana.network.OpenScriptoriumPacket;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** A table two blocks long. Its halves are placed and broken together, with the grimoire on a pedestal between them. */
public final class ScriptoriumBlock extends BaseEntityBlock {
    public static final BooleanProperty HAS_GRIMOIRE = BooleanProperty.create("has_grimoire");
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<ScriptoriumPart> PART = EnumProperty.create("part", ScriptoriumPart.class);
    /** Shape of a half, by the direction of the other half. */
    private static final VoxelShape
            NORTH_SHAPE = shape(box(1, 0, 0, 15, 10, 15), box(3, 12, 0, 13, 17, 7)),
            SOUTH_SHAPE = shape(box(1, 0, 1, 15, 10, 16), box(3, 12, 9, 13, 17, 16)),
            WEST_SHAPE = shape(box(0, 0, 1, 15, 10, 15), box(0, 12, 3, 7, 17, 13)),
            EAST_SHAPE = shape(box(1, 0, 1, 16, 10, 15), box(9, 12, 3, 16, 17, 13));

    public ScriptoriumBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HAS_GRIMOIRE, false).setValue(FACING, Direction.NORTH).setValue(PART, ScriptoriumPart.MAIN));
    }

    private static VoxelShape shape(VoxelShape body, VoxelShape pedestal) {
        return Shapes.or(box(0, 10, 0, 16, 12, 16), body, pedestal);
    }

    // ------------------------------------------------------------------ halves

    /** Direction from this half to the other one. */
    private static Direction otherHalf(BlockState state) {
        Direction facing = state.getValue(FACING);
        return state.getValue(PART) == ScriptoriumPart.MAIN ? facing.getClockWise() : facing.getCounterClockWise();
    }

    private static boolean isPair(BlockState state, BlockState other) {
        return other.is(state.getBlock()) && other.getValue(FACING) == state.getValue(FACING) && other.getValue(PART) != state.getValue(PART);
    }

    /** Middle of the whole table, where the pedestal stands. */
    public static Vec3 center(BlockState state, BlockPos pos) {
        return Vec3.atCenterOf(pos).relative(otherHalf(state), 0.5);
    }

    /** The table grows to the first free side; without room for both halves it is not placed. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        for (ScriptoriumPart part : ScriptoriumPart.values()) {
            BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(PART, part);
            BlockPos other = context.getClickedPos().relative(otherHalf(state));
            if (level.getBlockState(other).canBeReplaced(context) && level.getWorldBorder().isWithinBounds(other)
                    && level.isUnobstructed(state.cycle(PART), other, CollisionContext.empty())) return state;
        }
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) level.setBlockAndUpdate(pos.relative(otherHalf(state)), state.cycle(PART));
    }

    /** A half disappears with the other one; the side half mirrors whether the main one holds the book. */
    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction != otherHalf(state)) return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
        if (!isPair(state, neighbor)) return Blocks.AIR.defaultBlockState();
        return state.getValue(PART) == ScriptoriumPart.SIDE ? state.setValue(HAS_GRIMOIRE, neighbor.getValue(HAS_GRIMOIRE)) : state;
    }

    /** In creative the main half must go first and silently, or breaking the side one would drop the table. */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(PART) == ScriptoriumPart.SIDE) {
            BlockPos main = pos.relative(otherHalf(state));
            BlockState mainState = level.getBlockState(main);
            if (isPair(state, mainState)) {
                level.setBlock(main, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, main, Block.getId(mainState));
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    // ------------------------------------------------------------------ grimoire

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(PART) == ScriptoriumPart.SIDE) {
            BlockPos main = pos.relative(otherHalf(state));
            BlockState mainState = level.getBlockState(main);
            return isPair(state, mainState) ? use(mainState, level, main, player, hand, hit) : InteractionResult.PASS;
        }
        if (hand != InteractionHand.MAIN_HAND && state.getValue(HAS_GRIMOIRE)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        boolean hasBook = state.getValue(HAS_GRIMOIRE);
        boolean insert = !hasBook && held.is(ModItems.ANCIENT_GRIMOIRE.get());
        // Let the off hand try to insert the book before complaining that it is missing.
        if (!hasBook && !insert && hand == InteractionHand.MAIN_HAND && player.getOffhandItem().is(ModItems.ANCIENT_GRIMOIRE.get())) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof ScriptoriumBlockEntity table)) return InteractionResult.PASS;

        if (insert) {
            table.insert(held.split(1));
            level.setBlockAndUpdate(pos, state.setValue(HAS_GRIMOIRE, true));
            level.playSound(null, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1, 0.8f);
        } else if (!hasBook) {
            player.displayClientMessage(Component.translatable("message.ancientarcana.needs_grimoire"), true);
        } else if (player.isSecondaryUseActive()) {
            ItemStack book = table.remove();
            level.setBlockAndUpdate(pos, state.setValue(HAS_GRIMOIRE, false));
            if (!player.addItem(book)) player.drop(book, false);
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1, 0.7f);
        } else if (player instanceof ServerPlayer serverPlayer) {
            Network.toPlayer(serverPlayer, new OpenScriptoriumPacket(pos));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ScriptoriumBlockEntity table && table.hasGrimoire()) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, table.remove());
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(HAS_GRIMOIRE) || state.getValue(PART) != ScriptoriumPart.MAIN) return;
        Vec3 center = center(state, pos);
        for (int i = 0; i < 2; i++) {
            level.addParticle(ModParticles.GLYPH.get(), center.x - 0.3 + random.nextDouble() * 0.6, pos.getY() + 1.4,
                    center.z - 0.3 + random.nextDouble() * 0.6, (random.nextDouble() - 0.5) * 0.02, 0.02 + random.nextDouble() * 0.02, (random.nextDouble() - 0.5) * 0.02);
        }
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(HAS_GRIMOIRE, FACING, PART); }
    @Override public BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : state.setValue(FACING, mirror.mirror(state.getValue(FACING))).cycle(PART);
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (otherHalf(state)) {
            case NORTH -> NORTH_SHAPE;
            case SOUTH -> SOUTH_SHAPE;
            case WEST -> WEST_SHAPE;
            default -> EAST_SHAPE;
        };
    }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) { return false; }
    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == ScriptoriumPart.MAIN ? new ScriptoriumBlockEntity(pos, state) : null;
    }
    @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide && state.getValue(HAS_GRIMOIRE)
                ? createTickerHelper(type, ModBlocks.SCRIPTORIUM_ENTITY.get(), ScriptoriumBlockEntity::animate) : null;
    }
}
