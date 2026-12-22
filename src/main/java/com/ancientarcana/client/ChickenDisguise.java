package com.ancientarcana.client;

import com.ancientarcana.AncientArcana;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/** Draws a chicken in place of the entities under Chickenmancy. Everything else about them stays the same. */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID, value = Dist.CLIENT)
public final class ChickenDisguise {
    /** The stand-in chicken only exists to be drawn; it is never added to the world. */
    private static final class Disguise {
        final Chicken chicken;
        int ticks;

        Disguise(Chicken chicken, int ticks) {
            this.chicken = chicken;
            this.ticks = ticks;
        }
    }

    private static final Map<Integer, Disguise> DISGUISES = new HashMap<>();

    private ChickenDisguise() {}

    public static void receive(int entityId, int ticks) {
        var level = Minecraft.getInstance().level;
        if (level == null || ticks <= 0) {
            DISGUISES.remove(entityId);
            return;
        }
        Disguise current = DISGUISES.get(entityId);
        if (current != null && current.chicken.level() == level) {
            current.ticks = ticks;
            return;
        }
        Chicken chicken = EntityType.CHICKEN.create(level);
        if (chicken == null) return;
        chicken.setId(Integer.MIN_VALUE + entityId); // never the id of a real entity
        DISGUISES.put(entityId, new Disguise(chicken, ticks));
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { DISGUISES.clear(); }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused()) return;
        DISGUISES.entrySet().removeIf(entry -> {
            Disguise disguise = entry.getValue();
            if (--disguise.ticks < 0) return true;
            if (mc.level.getEntity(entry.getKey()) instanceof LivingEntity entity) animate(disguise.chicken, entity);
            return false;
        });
    }

    private static void animate(Chicken chicken, LivingEntity entity) {
        chicken.walkAnimation.update(entity.walkAnimation.speed(), 1);
        chicken.oFlap = chicken.flap;
        chicken.oFlapSpeed = chicken.flapSpeed;
        boolean ground = entity.onGround() || entity.isPassenger();
        chicken.flapSpeed = Mth.clamp(chicken.flapSpeed + (ground ? -0.3f : 1.2f), 0, 1);
        chicken.flapping = (ground ? chicken.flapping : Math.max(1, chicken.flapping)) * 0.9f;
        chicken.flap += chicken.flapping * 2;
    }

    @SubscribeEvent
    public static void render(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity entity = event.getEntity();
        Disguise disguise = DISGUISES.get(entity.getId());
        if (disguise == null) return;
        event.setCanceled(true);
        Chicken chicken = disguise.chicken;
        chicken.setPos(entity.position());
        chicken.xo = entity.xo;
        chicken.yo = entity.yo;
        chicken.zo = entity.zo;
        chicken.setYRot(entity.getYRot());
        chicken.setXRot(entity.getXRot());
        chicken.yRotO = entity.yRotO;
        chicken.xRotO = entity.xRotO;
        chicken.yBodyRot = entity.yBodyRot;
        chicken.yBodyRotO = entity.yBodyRotO;
        chicken.yHeadRot = entity.yHeadRot;
        chicken.yHeadRotO = entity.yHeadRotO;
        chicken.tickCount = entity.tickCount;
        chicken.hurtTime = entity.hurtTime;
        chicken.deathTime = entity.deathTime;
        chicken.setInvisible(entity.isInvisible());
        float yaw = Mth.rotLerp(event.getPartialTick(), entity.yRotO, entity.getYRot());
        Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(chicken)
                .render(chicken, yaw, event.getPartialTick(), event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight());
    }
}
