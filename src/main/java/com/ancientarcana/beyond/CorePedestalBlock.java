package com.ancientarcana.beyond;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Holds one Core. Only hands can put it there or take it back: it is not a container for hoppers. */
public final class CorePedestalBlock extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(box(1, 0, 1, 15, 3, 15), box(4, 3, 4, 12, 11, 12), box(2, 11, 2, 14, 14, 14));

    public CorePedestalBlock(Properties properties) { super(properties); }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) { return false; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CorePedestalBlockEntity(pos, state); }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CorePedestalBlockEntity pedestal)) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        boolean core = CorePedestalBlockEntity.isCore(stack);
        if (!core && (hand == InteractionHand.OFF_HAND || !stack.isEmpty() || CorePedestalBlockEntity.isCore(player.getOffhandItem()) || pedestal.item().isEmpty())) return InteractionResult.PASS;
        if (core && !pedestal.item().isEmpty()) return InteractionResult.CONSUME;
        if (level instanceof ServerLevel server) {
            if (RiftData.get(server.getServer()).isReserved(server, pos)) {
                player.displayClientMessage(Component.translatable("message.ancientarcana.convergence.ritual").withStyle(ChatFormatting.LIGHT_PURPLE), true);
                return InteractionResult.CONSUME;
            }
            if (core) OfferingBlock.insert(server, pedestal, player, stack);
            else OfferingBlock.take(server, pedestal, player, hand);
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
}
