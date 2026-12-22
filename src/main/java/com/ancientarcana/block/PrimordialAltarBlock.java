package com.ancientarcana.block;

import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.entity.ThePrimordial;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Stands in the middle of a chamber whose boss is dead, and only then: it appears when that boss dies and gives way to
 * it when an offering is made. It cannot be broken, or the temple would lose its boss for good.
 */
public final class PrimordialAltarBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 3, 16), box(3, 3, 3, 13, 10, 13), box(1, 10, 1, 15, 14, 15));

    public PrimordialAltarBlock(Properties properties) { super(properties); }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) { return false; }

    public static void appear(ServerLevel level, BlockPos pos) {
        // Whatever players left in its place is given back.
        level.destroyBlock(pos, true);
        level.setBlockAndUpdate(pos, ModBlocks.PRIMORDIAL_ALTAR.get().defaultBlockState());
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(pos), e -> !(e instanceof ThePrimordial))) e.teleportTo(e.getX(), pos.getY() + 1, e.getZ());
        Vec3 top = Vec3.atBottomCenterOf(pos).add(0, 1, 0);
        for (Affinity a : Affinity.values()) level.sendParticles(a.particle, top.x, top.y, top.z, 20, 0.4, 0.5, 0.4, 0.08);
        SpellFx.sound(level, top, SoundEvents.BEACON_ACTIVATE, 1.5f, 0.6f);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(ModItems.PRIMORDIAL_OFFERING.get())) {
            // Asked once, and only when the other hand has nothing to offer either.
            if (hand == InteractionHand.OFF_HAND || player.getOffhandItem().is(ModItems.PRIMORDIAL_OFFERING.get())) return InteractionResult.PASS;
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.ancientarcana.altar").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level instanceof ServerLevel server) {
            if (!player.getAbilities().instabuild) stack.shrink(1);
            level.removeBlock(pos, false);
            ThePrimordial.rebirth(server, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        level.addParticle(Affinity.byIndex(random.nextInt(5)).particle, pos.getX() + random.nextDouble(), pos.getY() + 1, pos.getZ() + random.nextDouble(), 0, 0.05, 0);
    }
}
