package com.ancientarcana.beyond;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Takes its holder out of the Beyond without a portal, after five quiet seconds. */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID)
public final class ReturnSigilItem extends Item {
    public static final int CHANNEL = 100;
    private static final double MAX_MOVE = 1;
    /** Where each player began. */
    private static final Map<UUID, Vec3> STARTS = new HashMap<>();

    public ReturnSigilItem(Properties properties) { super(properties); }

    @Override public int getUseDuration(ItemStack stack) { return CHANNEL; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BOW; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.dimension() != RiftData.BEYOND) {
            if (!level.isClientSide) RiftTravel.say(player, "sigil_elsewhere");
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide) {
            STARTS.put(player.getUUID(), player.position());
            SpellFx.sound((ServerLevel) level, player.position(), SoundEvents.BEACON_AMBIENT, 1, 1.4f);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(user instanceof ServerPlayer player)) return;
        Vec3 start = STARTS.get(player.getUUID());
        if (start == null || start.distanceToSqr(player.position()) > MAX_MOVE * MAX_MOVE) {
            interrupt(player);
            return;
        }
        if (remaining % 4 == 0) {
            double angle = remaining * 0.3;
            player.serverLevel().sendParticles(ParticleTypes.END_ROD, player.getX() + Math.cos(angle), player.getY() + 2.2 * (CHANNEL - remaining) / CHANNEL, player.getZ() + Math.sin(angle), 1, 0, 0, 0, 0);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof ServerPlayer player && level.dimension() == RiftData.BEYOND && STARTS.remove(player.getUUID()) != null) {
            if (RiftTravel.returnHome(player)) {
                if (!player.getAbilities().instabuild) stack.shrink(1);
            } else RiftTravel.say(player, "unsafe");
        }
        return stack;
    }

    private static void interrupt(ServerPlayer player) {
        STARTS.remove(player.getUUID());
        player.stopUsingItem();
        RiftTravel.say(player, "sigil_interrupted");
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damaged(LivingDamageEvent event) {
        if (event.getAmount() > 0 && event.getEntity() instanceof ServerPlayer player && player.isUsingItem() && player.getUseItem().is(ModItems.RETURN_SIGIL.get())) interrupt(player);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.ancientarcana.return_sigil.desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.ancientarcana.return_sigil.use").withStyle(ChatFormatting.DARK_AQUA));
    }
}
