package com.ancientarcana.entity;

import com.ancientarcana.magic.SpellFx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Quick corpse wrapped in shadows. It crouches for a moment and then lunges in a straight line; walls stop it. */
public final class GraveStalker extends CryptMob {
    private static final double LUNGE = 5, LUNGE_DAMAGE = 9, SPEED = 0.85;
    private static final int WINDUP = 12, LUNGE_TICKS = 8;
    private int lunging;
    private Vec3 from = Vec3.ZERO, direction = Vec3.ZERO;

    public GraveStalker(EntityType<? extends GraveStalker> type, Level level) { super(type, level, 8); }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 32).add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.ARMOR, 3)
                .add(Attributes.MOVEMENT_SPEED, 0.30).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override protected int blowInterval() { return 24; }
    @Override protected double specialRange() { return LUNGE; }
    @Override protected int windupTicks() { return WINDUP; }
    @Override protected int specialInterval() { return 180 - WINDUP; }

    @Override
    protected void onWindup(ServerLevel level, LivingEntity target) {
        SpellFx.around(level, ParticleTypes.LARGE_SMOKE, this, 12, 0.02);
        playSound(SoundEvents.PHANTOM_SWOOP, 1, 0.6f);
    }

    @Override
    protected void special(ServerLevel level) {
        LivingEntity target = getTarget();
        Vec3 to = target == null ? Vec3.directionFromRotation(0, yBodyRot) : target.position().subtract(position()).multiply(1, 0, 1);
        direction = to.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, yBodyRot) : to.normalize();
        from = position();
        lunging = LUNGE_TICKS;
        swing(InteractionHand.MAIN_HAND);
        playSound(SoundEvents.PHANTOM_BITE, 1, 0.7f);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (lunging <= 0) return;
        lunging--;
        getNavigation().stop();
        double left = LUNGE - position().subtract(from).horizontalDistance();
        LivingEntity hit = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4, 0, 0.4), e -> DarkCreature.isOutsider(e) && hasLineOfSight(e)).stream().findFirst().orElse(null);
        if (hit != null) blight(hit, LUNGE_DAMAGE);
        if (hit != null || left <= 0.1 || lunging == 0) {
            lunging = 0;
            setDeltaMovement(getDeltaMovement().multiply(0.1, 1, 0.1));
            return;
        }
        Vec3 step = direction.scale(Math.min(SPEED, left));
        setDeltaMovement(step.x, getDeltaMovement().y, step.z);
        SpellFx.around((ServerLevel) level(), ParticleTypes.SMOKE, this, 4, 0.01);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && random.nextInt(4) == 0) level().addParticle(ParticleTypes.SMOKE, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.01, 0);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.STRAY_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.STRAY_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.STRAY_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.8f; }
}
