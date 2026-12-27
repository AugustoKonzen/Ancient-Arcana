package com.ancientarcana.beyond;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Blocks of the circle. Losing one of them closes the rift at once. */
public final class ConvergenceParts {
    private ConvergenceParts() {}

    static void removed(BlockState state, Level level, BlockPos pos, BlockState next) {
        if (!state.is(next.getBlock()) && level instanceof ServerLevel server) RiftData.get(server.getServer()).blockRemoved(server, pos);
    }

    public static final class Bricks extends Block {
        public Bricks(Properties properties) { super(properties); }

        @Override
        @SuppressWarnings("deprecation")
        public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
            super.onRemove(state, level, pos, next, moved);
            removed(state, level, pos, next);
        }
    }

    public static final class Pillar extends RotatedPillarBlock {
        public Pillar(Properties properties) { super(properties); }

        @Override
        @SuppressWarnings("deprecation")
        public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
            super.onRemove(state, level, pos, next, moved);
            removed(state, level, pos, next);
        }
    }

    public static final class Slab extends SlabBlock {
        public Slab(Properties properties) { super(properties); }

        @Override
        @SuppressWarnings("deprecation")
        public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
            super.onRemove(state, level, pos, next, moved);
            removed(state, level, pos, next);
        }
    }

    /** Its glyph shines during the ritual and while the rift is open. */
    public static final class Rune extends Block {
        public static final BooleanProperty LIT = BlockStateProperties.LIT;

        public Rune(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(LIT, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(LIT); }

        @Override
        @SuppressWarnings("deprecation")
        public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
            super.onRemove(state, level, pos, next, moved);
            removed(state, level, pos, next);
        }
    }
}
