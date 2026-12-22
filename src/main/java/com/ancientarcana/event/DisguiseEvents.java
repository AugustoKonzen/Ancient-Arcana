package com.ancientarcana.event;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.network.DisguisePacket;
import com.ancientarcana.network.Network;
import com.ancientarcana.registry.ModEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Tells clients who looks like a chicken; the game only sends the effects of a creature to that creature. */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID)
public final class DisguiseEvents {
    private DisguiseEvents() {}

    @SubscribeEvent
    public static void added(MobEffectEvent.Added event) {
        MobEffectInstance old = event.getOldEffectInstance();
        // The longer of the two is the one that stays.
        if (isDisguise(event.getEffectInstance())) send(event.getEntity(), Math.max(event.getEffectInstance().getDuration(), old == null ? 0 : old.getDuration()));
    }

    @SubscribeEvent
    public static void removed(MobEffectEvent.Remove event) {
        if (event.getEffect() == ModEffects.CHICKEN.get()) send(event.getEntity(), 0);
    }

    @SubscribeEvent
    public static void expired(MobEffectEvent.Expired event) {
        if (isDisguise(event.getEffectInstance())) send(event.getEntity(), 0);
    }

    @SubscribeEvent
    public static void startTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof LivingEntity target && event.getEntity() instanceof ServerPlayer viewer && remaining(target) > 0) {
            Network.toPlayer(viewer, new DisguisePacket(target.getId(), remaining(target)));
        }
    }

    /** Own state of a player that has just entered a world. */
    static void sync(ServerPlayer player) { Network.toPlayer(player, new DisguisePacket(player.getId(), remaining(player))); }

    private static int remaining(LivingEntity entity) {
        MobEffectInstance effect = entity.getEffect(ModEffects.CHICKEN.get());
        return effect == null ? 0 : effect.getDuration();
    }

    private static boolean isDisguise(MobEffectInstance effect) { return effect != null && effect.getEffect() == ModEffects.CHICKEN.get(); }

    private static void send(LivingEntity entity, int ticks) {
        if (!entity.level().isClientSide) Network.toTrackingAndSelf(entity, new DisguisePacket(entity.getId(), ticks));
    }
}
