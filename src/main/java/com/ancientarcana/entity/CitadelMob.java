package com.ancientarcana.entity;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/** One of the creatures the convergence made. None of them ever died, so none is undead. */
public abstract class CitadelMob extends DungeonMob implements ArcaneCreature {
    protected CitadelMob(EntityType<? extends CitadelMob> type, Level level, int experience) { super(type, level, experience); }

    @Override protected Class<?> kin() { return ArcaneCreature.class; }

    protected static float scaled(double damage) { return (float) (damage * AAConfig.ARCANE_CREATURE_POWER.get()); }
    protected final boolean strike(LivingEntity target, Element element, double damage) { return target.hurt(Targeting.damage(element, this, this), scaled(damage)); }

    protected final List<LivingEntity> outsiders(double reach, double height) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, height, reach),
                e -> ArcaneCreature.isOutsider(e) && e.position().subtract(position()).horizontalDistance() <= reach + e.getBbWidth() / 2 && hasLineOfSight(e));
    }

    protected final ArcaneBolt shoot(LivingEntity target, Element element, double damage, float speed) {
        ArcaneBolt bolt = new ArcaneBolt(this, element, scaled(damage));
        Vec3 to = target.getEyePosition().add(0, -0.3, 0).subtract(bolt.position());
        bolt.shoot(to.x, to.y, to.z, speed, 2);
        level().addFreshEntity(bolt);
        swing(InteractionHand.MAIN_HAND);
        playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 0.8f, element == Element.LIGHT ? 1.3f : 0.8f);
        return bolt;
    }

    /** Fights from some distance, on foot, and only touches whoever corners it. */
    protected class SkirmishGoal extends Goal {
        private static final double NEAR = 5, FAR = 11, TOUCH = 2.2;
        private final int reload;
        private int wait = 20, reposition, nextBlow;

        /** @param reload ticks between shots, or 0 for those that only have special attacks */
        protected SkirmishGoal(int reload) {
            this.reload = reload;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        protected void fire(LivingEntity target) {}
        protected boolean touches() { return true; }

        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { getNavigation().stop(); }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            boolean visible = getSensing().hasLineOfSight(target);
            double distance = distanceTo(target);
            if (isPose(Pose.NONE)) {
                if (--reposition <= 0) move(target, distance, visible);
                if (touches() && visible && distance < TOUCH && tickCount >= nextBlow) {
                    nextBlow = tickCount + blowInterval();
                    swing(InteractionHand.MAIN_HAND);
                    doHurtTarget(target);
                }
            }
            if (reload > 0 && --wait <= 0 && visible && distance <= 16 && isPose(Pose.NONE)) {
                wait = reload;
                fire(target);
            }
        }

        private void move(LivingEntity target, double distance, boolean visible) {
            reposition = 10 + random.nextInt(10);
            if (distance > FAR || !visible) getNavigation().moveTo(target, 1.05);
            else {
                Vec3 to = distance < NEAR ? DefaultRandomPos.getPosAway(CitadelMob.this, 8, 4, target.position())
                        : position().subtract(target.position()).multiply(1, 0, 1).yRot(random.nextBoolean() ? 0.5f : -0.5f).add(target.position());
                if (to != null) getNavigation().moveTo(to.x, distance < NEAR ? to.y : getY(), to.z, 1);
            }
        }
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.5f; }
}
