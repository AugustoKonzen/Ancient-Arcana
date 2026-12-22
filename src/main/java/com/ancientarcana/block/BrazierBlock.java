package com.ancientarcana.block;

import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Decorative brazier. Touching it with an essence, which is not consumed, changes the element of its flame. */
public final class BrazierBlock extends Block {
    public static final EnumProperty<Affinity> AFFINITY = EnumProperty.create("affinity", Affinity.class);
    private static final VoxelShape SHAPE = Shapes.or(box(5, 0, 5, 11, 7, 11), box(2, 7, 2, 14, 12, 14));

    public BrazierBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AFFINITY, Affinity.FIRE));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(AFFINITY); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) { return false; }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        for (Affinity affinity : Affinity.values()) {
            if (!player.getItemInHand(hand).is(ModItems.ESSENCES.get(affinity).get())) continue;
            if (state.getValue(AFFINITY) == affinity) return InteractionResult.PASS;
            level.setBlockAndUpdate(pos, state.setValue(AFFINITY, affinity));
            level.playSound(player, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6f, 1.4f);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        for (int i = 0; i < 2; i++) {
            level.addParticle(state.getValue(AFFINITY).particle, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.9 + random.nextDouble() * 0.4,
                    pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.03, 0);
        }
    }
}
