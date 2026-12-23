package com.ancientarcana.entity;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;

/** Walks and strikes at its own pace, and has one special attack announced by its pose. */
public abstract class SanctuaryMob extends Monster implements LightCreature {
    protected enum Pose { NONE, WINDUP, GUARD }

    private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(SanctuaryMob.class, EntityDataSerializers.INT);
    private int windup, special = 60, nextBlow;
    private float raised, raisedBefore;

    protected SanctuaryMob(EntityType<? extends SanctuaryMob> type, Level level, int experience) {
        super(type, level);
        xpReward = experience;
    }

    /** Ticks between plain blows. */
    protected abstract int blowInterval();
    protected abstract double specialRange();
    protected abstract int windupTicks();
    protected abstract int specialInterval();
    protected abstract void special(ServerLevel level);

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(POSE, 0);
    }

    protected final void pose(Pose pose) { entityData.set(POSE, pose.ordinal()); }
    protected final boolean isPose(Pose pose) { return entityData.get(POSE) == pose.ordinal(); }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new BlowGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, LightCreature.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (windup > 0) {
            getNavigation().stop();
            if (--windup == 0) {
                pose(Pose.NONE);
                special = specialInterval();
                special((ServerLevel) level());
            }
            return;
        }
        if (special > 0) special--;
        else if (isPose(Pose.NONE) && target != null && distanceTo(target) <= specialRange() && hasLineOfSight(target)) {
            windup = Math.max(1, windupTicks());
            pose(Pose.WINDUP);
            onWindup((ServerLevel) level(), target);
        }
    }

    /** The warning. */
    protected void onWindup(ServerLevel level, LivingEntity target) {}

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide) return;
        raisedBefore = raised;
        raised = Mth.clamp(raised + (isPose(Pose.WINDUP) ? 0.12f : -0.25f), 0, 1);
    }

    /** 0: at rest, 1: about to strike. */
    public float raisedArms(float partialTick) { return Mth.lerp(partialTick, raisedBefore, raised); }
    public boolean isGuarding() { return isPose(Pose.GUARD); }

    protected static float scaled(double damage) { return (float) (damage * AAConfig.LIGHT_CREATURE_POWER.get()); }

    protected final boolean burn(LivingEntity target, double damage) { return target.hurt(Targeting.damage(Element.LIGHT, this, this), scaled(damage)); }

    protected static boolean isOutsider(LivingEntity entity) { return !(entity instanceof LightCreature) && entity.isAlive(); }

    protected final boolean isInFront(Vec3 point, double halfAngleDegrees) {
        Vec3 to = point.subtract(position()).multiply(1, 0, 1), facing = Vec3.directionFromRotation(0, yBodyRot);
        return to.lengthSqr() < 1.0E-4 || to.normalize().dot(facing) >= Math.cos(Math.toRadians(halfAngleDegrees));
    }

    @Override public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) { return true; }

    /** Vanilla fixes the pause between blows at one second. */
    private final class BlowGoal extends MeleeAttackGoal {
        BlowGoal() { super(SanctuaryMob.this, 1, true); }

        @Override
        protected void checkAndPerformAttack(LivingEntity target, double distanceSqr) {
            if (distanceSqr > getAttackReachSqr(target) || tickCount < nextBlow || windup > 0 || !hasLineOfSight(target)) return;
            nextBlow = tickCount + blowInterval();
            swing(InteractionHand.MAIN_HAND);
            doHurtTarget(target);
        }
    }
}
