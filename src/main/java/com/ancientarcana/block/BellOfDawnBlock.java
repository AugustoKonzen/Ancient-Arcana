package com.ancientarcana.block;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.worldgen.SanctuaryData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Hangs at the top of the sanctuary. The first time it rings, the door of the Sanctum of Dawn opens for good. */
public final class BellOfDawnBlock extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(box(1, 0, 1, 15, 3, 15), box(3, 3, 3, 13, 13, 13), box(6, 13, 6, 10, 16, 10));

    public BellOfDawnBlock(Properties properties) { super(properties); }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) { return false; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new SanctuaryBlockEntity(pos, state); }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            Vec3 center = Vec3.atCenterOf(pos);
            SpellFx.sound(server, center, SoundEvents.BELL_BLOCK, 6, 0.5f);
            server.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 12, 0.4, 0.4, 0.4, 0.05);
            if (SanctuaryData.get(server).ring(server, pos)) {
                SpellFx.sound(server, center, SoundEvents.BELL_RESONATE, 6, 0.5f);
                server.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 150, 2, 2, 2, 0.15);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
