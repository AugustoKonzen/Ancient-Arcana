package com.ancientarcana.beyond;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Surface of an open portal. Without one around it, it vanishes. */
public final class ArcaneRiftBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /** Whether each block draws its own piece. Without a frame, the altar draws the whole rift. */
    public static final BooleanProperty FRAMED = BooleanProperty.create("framed");
    private static final VoxelShape X = box(0, 0, 6, 16, 16, 10), Z = box(6, 0, 0, 10, 16, 16);

    public ArcaneRiftBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AXIS, Direction.Axis.X).setValue(FRAMED, true));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(AXIS, FRAMED); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return !state.getValue(FRAMED) ? Shapes.empty() : state.getValue(AXIS) == Direction.Axis.Z ? Z : X; }
    @Override public RenderShape getRenderShape(BlockState state) { return state.getValue(FRAMED) ? RenderShape.MODEL : RenderShape.INVISIBLE; }
    @Override public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) { return ItemStack.EMPTY; }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90 ? state.cycle(AXIS) : state;
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        // The game asks this of a player only when it moves, so {@link RiftTravel} looks for them by itself.
        if (level instanceof ServerLevel server && !(entity instanceof net.minecraft.world.entity.player.Player)) RiftTravel.touch(server, pos, entity);
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (RiftData.get(level.getServer()).passage(level, pos) == null) level.removeBlock(pos, false);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(120) == 0) level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6f, 0.5f + random.nextFloat() * 0.3f, false);
        if (random.nextInt(2) == 0) level.addParticle(random.nextInt(5) == 0 ? ParticleTypes.END_ROD : ParticleTypes.PORTAL, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(),
                (random.nextDouble() - 0.5) * 0.1, state.getValue(FRAMED) ? (random.nextDouble() - 0.5) * 0.1 : 0.04 + random.nextDouble() * 0.05, (random.nextDouble() - 0.5) * 0.1);
    }

    /** Pathfinding mobs treat it like open air. */
    @Override @SuppressWarnings("deprecation") public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.level.pathfinder.PathComputationType type) { return true; }
}
