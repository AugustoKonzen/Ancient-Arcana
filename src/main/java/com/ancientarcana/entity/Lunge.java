package com.ancientarcana.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Predicate;

/** Run in a straight line, decided before it begins. It is plain movement, so walls and pits do to it what they always do. */
final class Lunge {
    private Vec3 from = Vec3.ZERO, direction = Vec3.ZERO;
    private double length, speed;
    private int ticks;

    boolean isActive() { return ticks > 0; }

    void begin(Mob mob, Vec3 towards, double length, double speed) {
        Vec3 flat = towards.multiply(1, 0, 1);
        direction = flat.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, mob.yBodyRot) : flat.normalize();
        from = mob.position();
        this.length = length;
        this.speed = speed;
        ticks = Mth.ceil(length / speed) + 3;
    }

    void stop(Mob mob) {
        ticks = 0;
        mob.setDeltaMovement(mob.getDeltaMovement().multiply(0.1, 1, 0.1));
    }

    /** To be called before the mob moves. @return those it is running into, who see it come */
    List<LivingEntity> tick(Mob mob, double reach, Predicate<LivingEntity> filter) {
        ticks--;
        mob.getNavigation().stop();
        double left = length - mob.position().subtract(from).horizontalDistance();
        List<LivingEntity> hit = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(reach, 0, reach), e -> filter.test(e) && mob.hasLineOfSight(e));
        if (left <= 0.1 || ticks <= 0 || mob.horizontalCollision && mob.position().distanceTo(from) > 0.5) stop(mob);
        else {
            Vec3 step = direction.scale(Math.min(speed, left));
            mob.setDeltaMovement(step.x, mob.getDeltaMovement().y, step.z);
        }
        return hit;
    }
}
