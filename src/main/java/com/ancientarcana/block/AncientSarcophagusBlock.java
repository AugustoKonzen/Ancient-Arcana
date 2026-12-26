package com.ancientarcana.block;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.worldgen.CryptData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Where the Ancient Lich sleeps. It only does something in the place where a crypt was generated: taken away and put back it
 * works again, and anywhere else it is an ornament. The encounter itself is kept by {@link CryptData}.
 */
public final class AncientSarcophagusBlock extends SarcophagusBlock {
    public AncientSarcophagusBlock(Properties properties) { super(properties); }

    @Override
    protected InteractionResult touch(BlockState state, Level level, BlockPos head, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean offering = stack.is(ModItems.NECROTIC_OFFERING.get());
        // Asked once, and only when the other hand has nothing to offer either.
        if (!offering && (hand == InteractionHand.OFF_HAND || player.getOffhandItem().is(ModItems.NECROTIC_OFFERING.get()))) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            CryptData data = CryptData.get(server);
            CryptData.Refusal refusal = data.refusal(server, head);
            if (refusal != null) say(player, refusal.name().toLowerCase(Locale.ROOT));
            else if (data.awaken(server, head)) return InteractionResult.CONSUME;
            else if (!offering) say(player, "empty");
            else if (data.startRitual(server, head)) {
                if (!player.getAbilities().instabuild) stack.shrink(1);
                SpellFx.sound(server, Vec3.atCenterOf(head), SoundEvents.SOUL_ESCAPE, 3, 0.5f);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void say(Player player, String key) {
        player.displayClientMessage(Component.translatable("message.ancientarcana.ancient_sarcophagus." + key).withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel server) CryptData.get(server).sarcophagusPlaced(server, pos);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (state.getValue(HEAD) && !state.is(next.getBlock()) && level instanceof ServerLevel server) CryptData.get(server).sarcophagusRemoved(server, pos);
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.SOUL, pos.getX() + random.nextDouble(), pos.getY() + 0.95, pos.getZ() + random.nextDouble(), 0, 0.03, 0);
    }
}
