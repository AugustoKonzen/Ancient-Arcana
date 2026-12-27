package com.ancientarcana.block;

import com.ancientarcana.registry.ModItems;
import com.ancientarcana.worldgen.CitadelData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.property.Properties;

import java.util.Locale;
import java.util.Map;

/**
 * Seat of The First Arcanist, and the altar that brings it back. It only does something in the place where a citadel was generated: taken away
 * and put back it works again, and anywhere else it is an ornament. The encounter itself is kept by {@link CitadelData}.
 */
public final class ThroneBlock extends BaseEntityBlock {
    /** Where whoever sat on it would look. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape SEAT = box(0, 0, 0, 16, 9, 16);
    private static final Map<Direction, VoxelShape> SHAPES = Map.of(Direction.NORTH, Shapes.or(SEAT, box(0, 9, 11, 16, 24, 16)), Direction.SOUTH, Shapes.or(SEAT, box(0, 9, 0, 16, 24, 5)),
            Direction.WEST, Shapes.or(SEAT, box(11, 9, 0, 16, 24, 16)), Direction.EAST, Shapes.or(SEAT, box(0, 9, 0, 5, 24, 16)));

    public ThroneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
    @Override public BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override public BlockState mirror(BlockState state, Mirror mirror) { return state.setValue(FACING, mirror.mirror(state.getValue(FACING))); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPES.get(state.getValue(FACING)); }
    @Override public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) { return false; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ThroneBlockEntity(pos, state); }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        boolean offering = stack.is(ModItems.ARCANIST_OFFERING.get());
        // Asked once, and only when the other hand has nothing to offer either.
        if (!offering && (hand == InteractionHand.OFF_HAND || player.getOffhandItem().is(ModItems.ARCANIST_OFFERING.get()))) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            CitadelData data = CitadelData.get(server);
            CitadelData.Refusal refusal = data.refusal(server, pos);
            if (refusal != null) say(player, refusal.name().toLowerCase(Locale.ROOT));
            else if (!offering) say(player, "empty");
            else if (data.startRitual(server, pos) && !player.getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void say(Player player, String key) { player.displayClientMessage(Component.translatable("message.ancientarcana.throne_of_convergence." + key).withStyle(ChatFormatting.LIGHT_PURPLE), true); }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && level instanceof ServerLevel server) CitadelData.get(server).throneRemoved(server, pos);
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) level.addParticle(random.nextBoolean() ? ParticleTypes.WITCH : ParticleTypes.END_ROD, pos.getX() + random.nextDouble(), pos.getY() + 0.6 + random.nextDouble() * 1.4, pos.getZ() + random.nextDouble(), 0, 0.02, 0);
    }
}
