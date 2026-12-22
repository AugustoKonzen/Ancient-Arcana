package com.ancientarcana.magic;

import com.ancientarcana.spell.Element;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** Shared target selection and damage helpers. */
public final class Targeting {
    private static final double AIM_ASSIST = 0.3;

    private Targeting() {}

    /** Whether an offensive spell of the caster may affect the entity (excludes the caster's own minions and pets). */
    public static boolean canHarm(Player caster, Entity target) {
        if (target == caster || !target.isAlive() || target.isSpectator() || !(target instanceof LivingEntity)) return false;
        if (target instanceof OwnableEntity owned && caster.getUUID().equals(owned.getOwnerUUID())) return false;
        return !(target instanceof Player other) || caster.canHarmPlayer(other);
    }

    public static BlockHitResult clipBlocks(Entity viewer, Vec3 from, Vec3 to) {
        return viewer.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
    }

    /** End of the caster's line of sight: the first block hit, or the maximum range. */
    public static Vec3 sightEnd(LivingEntity viewer, double range) {
        Vec3 eye = viewer.getEyePosition();
        return clipBlocks(viewer, eye, eye.add(viewer.getLookAngle().scale(range))).getLocation();
    }

    /** Living entities crossed by a segment, nearest first. */
    public static List<LivingEntity> alongLine(Level level, Vec3 from, Vec3 to, double radius, Predicate<LivingEntity> filter) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(radius + 1), e -> {
            AABB box = e.getBoundingBox().inflate(radius);
            return filter.test(e) && (box.contains(from) || box.clip(from, to).isPresent());
        }).stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(from))).toList();
    }

    @Nullable
    public static LivingEntity inSight(LivingEntity viewer, double range, Predicate<LivingEntity> filter) {
        List<LivingEntity> hits = alongLine(viewer.level(), viewer.getEyePosition(), sightEnd(viewer, range), AIM_ASSIST,
                e -> e != viewer && e.isAlive() && !e.isSpectator() && filter.test(e));
        return hits.isEmpty() ? null : hits.get(0);
    }

    /** Entities inside a cone in front of the viewer, with line of sight. */
    public static <T extends Entity> List<T> inCone(LivingEntity viewer, Class<T> type, double range, double halfAngleDegrees, Predicate<T> filter) {
        Vec3 eye = viewer.getEyePosition();
        Vec3 look = viewer.getLookAngle();
        double minDot = Math.cos(Math.toRadians(halfAngleDegrees));
        return viewer.level().getEntitiesOfClass(type, viewer.getBoundingBox().inflate(range), e -> {
            if (e == viewer || !filter.test(e)) return false;
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double distance = to.length();
            if (distance > range + e.getBbWidth()) return false;
            // Very close entities are always hit, otherwise wide mobs at point-blank range would be missed.
            return (distance < 1.5 && to.dot(look) > 0 || to.normalize().dot(look) >= minDot) && viewer.hasLineOfSight(e);
        });
    }

    public static DamageSource damage(Element element, Entity direct, @Nullable Entity caster) {
        var type = direct.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(element.damageType);
        return new DamageSource(type, direct, caster);
    }

    public static boolean hurt(ServerPlayer caster, Element element, LivingEntity target, float amount) {
        return target.hurt(damage(element, caster, caster), amount);
    }

    /** Adds velocity and makes sure players receive it too. */
    public static void push(Entity target, Vec3 velocity) {
        target.setDeltaMovement(target.getDeltaMovement().add(velocity));
        target.hasImpulse = true;
        target.hurtMarked = true;
    }
}
