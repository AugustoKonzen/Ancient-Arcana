package com.ancientarcana.block;

import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.worldgen.TempleSeals;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** One of the five locks of the way down. A bare touch is enough, and a destroyed seal no longer locks anything. */
public final class SealBlock extends Block {
    public static final BooleanProperty ACTIVE = BlockStateProperties.LIT;
    private final Affinity affinity;

    public SealBlock(Affinity affinity, Properties properties) {
        super(properties);
        this.affinity = affinity;
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(ACTIVE); }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(ACTIVE)) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            level.setBlockAndUpdate(pos, state.setValue(ACTIVE, true));
            Vec3 center = Vec3.atCenterOf(pos);
            server.sendParticles(affinity.particle, center.x, center.y, center.z, 80, 0.5, 0.5, 0.5, 0.15);
            SpellFx.sound(server, center, SoundEvents.BEACON_ACTIVATE, 1.5f, 1.2f);
            TempleSeals.update(server, pos, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (!next.is(this) && !state.getValue(ACTIVE) && level instanceof ServerLevel server) TempleSeals.update(server, pos, null);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(ACTIVE) && random.nextInt(4) != 0) return;
        level.addParticle(affinity.particle, pos.getX() + random.nextDouble(), pos.getY() + 1.05, pos.getZ() + random.nextDouble(), 0, 0.05, 0);
    }
}
