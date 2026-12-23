package com.ancientarcana.block;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.worldgen.SanctuaryData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;
import javax.annotation.Nullable;

/**
 * Center of the arena. It only does something in the place where a sanctuary was generated: taken away and put back it works
 * again, and anywhere else it is an ornament. The encounter itself is kept by {@link SanctuaryData}.
 */
public final class RadiantAltarBlock extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 3, 16), box(3, 3, 3, 13, 10, 13), box(1, 10, 1, 15, 14, 15));

    public RadiantAltarBlock(Properties properties) { super(properties); }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) { return false; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new SanctuaryBlockEntity(pos, state); }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != ModBlocks.SANCTUARY_ENTITY.get() ? null : (BlockEntityTicker<T>) (BlockEntityTicker<SanctuaryBlockEntity>) SanctuaryBlockEntity::tickAltar;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        boolean offering = stack.is(ModItems.SACRED_OFFERING.get());
        // Asked once, and only when the other hand has nothing to offer either.
        if (!offering && (hand == InteractionHand.OFF_HAND || player.getOffhandItem().is(ModItems.SACRED_OFFERING.get()))) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            SanctuaryData data = SanctuaryData.get(server);
            SanctuaryData.Refusal refusal = data.refusal(server, pos);
            if (refusal != null) say(player, refusal.name().toLowerCase(Locale.ROOT));
            else if (!offering) say(player, "empty");
            else if (data.startRitual(server, pos)) {
                if (!player.getAbilities().instabuild) stack.shrink(1);
                SpellFx.sound(server, Vec3.atCenterOf(pos), SoundEvents.BEACON_ACTIVATE, 1.5f, 0.6f);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void say(Player player, String key) {
        player.displayClientMessage(Component.translatable("message.ancientarcana.radiant_altar." + key).withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && level instanceof ServerLevel server) SanctuaryData.get(server).altarRemoved(server, pos);
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        level.addParticle(ParticleTypes.END_ROD, pos.getX() + random.nextDouble(), pos.getY() + 1, pos.getZ() + random.nextDouble(), 0, 0.04, 0);
    }
}
