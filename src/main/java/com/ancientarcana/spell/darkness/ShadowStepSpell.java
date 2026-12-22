package com.ancientarcana.spell.darkness;

import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import com.ancientarcana.spell.SpellMessages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Dashes as an invulnerable shadow up to the first obstacle, blinding whoever is crossed. */
public final class ShadowStepSpell extends Spell {
    public ShadowStepSpell() {
        super(define("shadow_step", School.DARKNESS, Element.DARKNESS).mana(500, 80).cooldown(8).tree(3, 0)
                .item(Items.ENDER_PEARL, 16).item(Items.OBSIDIAN, 8).item(Items.PHANTOM_MEMBRANE, 4).item(Items.ENDER_EYE, 1)
                .param("range", 14).param("travel_seconds", 0.3).param("blindness_seconds", 5));
    }

    @Override
    public int completionDelay(SpellContext ctx) {
        return Math.max(1, ctx.ticks("travel_seconds"));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        ServerPlayer caster = ctx.caster();
        caster.stopRiding();
        Vec3 from = caster.position();
        Vec3 to = destination(caster, ctx.look(), ctx.ranged("range"));
        if (to.distanceTo(from) < 1) return SpellEngine.fail(caster, SpellMessages.blocked());
        int duration = completionDelay(ctx);
        ctx.magic().dash = new PlayerMagic.ShadowDash(from, to, duration, ctx.poweredTicks("blindness_seconds"));
        com.ancientarcana.network.Network.toTrackingAndSelf(caster, new com.ancientarcana.network.ShadowPacket(caster.getId(), duration + 2));
        SpellFx.around(ctx.level(), ParticleTypes.LARGE_SMOKE, caster, 30, 0.03);
        SpellFx.sound(ctx.level(), from, SoundEvents.ENDERMAN_TELEPORT, 0.8f, 0.5f);
        return true;
    }

    /**
     * Sweeps the player's box along the path in small steps and keeps the last position where it fits,
     * so walls are never crossed and the destination always has room. Slides over the floor when aiming down.
     */
    private static Vec3 destination(ServerPlayer caster, Vec3 look, double range) {
        final double step = 0.25;
        Vec3 current = caster.position();
        AABB shape = caster.getDimensions(Pose.STANDING).makeBoundingBox(Vec3.ZERO).deflate(1.0E-3);
        for (double travelled = 0; travelled < range; travelled += step) {
            Vec3 next = current.add(look.scale(step));
            if (!free(caster, shape, next)) {
                next = current.add(look.x * step, 0, look.z * step);
                if (look.horizontalDistance() < 0.3 || !free(caster, shape, next)) break;
            }
            current = next;
        }
        return current;
    }

    private static boolean free(ServerPlayer caster, AABB shape, Vec3 pos) {
        ServerLevel level = caster.serverLevel();
        return level.isLoaded(BlockPos.containing(pos)) && level.getWorldBorder().isWithinBounds(pos.x, pos.z)
                && !level.getBlockCollisions(caster, shape.move(pos)).iterator().hasNext();
    }

    /** Advances the dash; called every tick by the engine. */
    public static void tickDash(ServerPlayer player, PlayerMagic magic) {
        PlayerMagic.ShadowDash dash = magic.dash;
        if (dash == null) return;
        Vec3 previous = dash.from.lerp(dash.to, (double) dash.ticks / dash.duration);
        dash.ticks++;
        Vec3 current = dash.from.lerp(dash.to, (double) dash.ticks / dash.duration);
        // teleport() wants the absolute rotation and sends the difference: passing the current one leaves the camera free.
        player.connection.teleport(current.x, current.y, current.z, player.getYRot(), player.getXRot(), EnumSet.of(RelativeMovement.X_ROT, RelativeMovement.Y_ROT));
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();

        Vec3 middle = new Vec3(0, player.getBbHeight() / 2, 0);
        for (LivingEntity crossed : Targeting.alongLine(player.level(), previous.add(middle), current.add(middle), 0.6, e -> Targeting.canHarm(player, e))) {
            if (dash.touched.add(crossed.getId())) crossed.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, dash.blindnessTicks), player);
        }
        SpellFx.line(player.serverLevel(), ParticleTypes.LARGE_SMOKE, previous.add(middle), current.add(middle), 0.3);
        if (dash.ticks >= dash.duration) {
            magic.dash = null;
            SpellFx.around(player.serverLevel(), ParticleTypes.SMOKE, player, 30, 0.05);
        }
    }
}
