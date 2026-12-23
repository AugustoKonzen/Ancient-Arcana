package com.ancientarcana.entity;

import com.ancientarcana.magic.SpellFx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Statue of a knight, slow and hard to break. Behind its raised shield it is only harder. */
public final class CathedralSentinel extends SanctuaryMob {
    private static final double SLAM_RADIUS = 4, SLAM_DAMAGE = 12;
    private static final float GUARD_REDUCTION = 0.4f;
    private static final int GUARD_TICKS = 40, GUARD_INTERVAL = 140;
    private int guard, guardRest = 80;

    public CathedralSentinel(EntityType<? extends CathedralSentinel> type, Level level) {
        super(type, level, 18);
        setMaxUpStep(1);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 80).add(Attributes.ATTACK_DAMAGE, 12).add(Attributes.ARMOR, 12)
                .add(Attributes.MOVEMENT_SPEED, 0.19).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.ATTACK_KNOCKBACK, 0.8).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override protected int blowInterval() { return 40; }
    @Override protected double specialRange() { return SLAM_RADIUS; }
    @Override protected int windupTicks() { return 20; }
    @Override protected int specialInterval() { return 180; }

    @Override
    protected void onWindup(ServerLevel level, LivingEntity target) {
        level.addFreshEntity(SpellVisual.circle(level, position(), windupTicks(), (float) SLAM_RADIUS * 2));
        playSound(SoundEvents.BEACON_POWER_SELECT, 1.2f, 0.6f);
    }

    @Override
    protected void special(ServerLevel level) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SLAM_RADIUS, 1.5, SLAM_RADIUS), SanctuaryMob::isOutsider)) {
            if (e.position().subtract(position()).horizontalDistance() <= SLAM_RADIUS + e.getBbWidth() / 2 && hasLineOfSight(e)) burn(e, SLAM_DAMAGE);
        }
        for (double r = 1; r <= SLAM_RADIUS; r++) SpellFx.ring(level, ParticleTypes.END_ROD, position().add(0, 0.2, 0), r, (int) (r * 10));
        SpellFx.sound(level, position(), SoundEvents.GENERIC_EXPLODE, 0.8f, 0.8f);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (guard > 0) {
            if (--guard == 0) pose(Pose.NONE);
        } else if (guardRest > 0) guardRest--;
        else if (isPose(Pose.NONE) && getTarget() != null && distanceTo(getTarget()) < 12) {
            guard = GUARD_TICKS;
            guardRest = GUARD_INTERVAL;
            pose(Pose.GUARD);
            playSound(SoundEvents.ARMOR_EQUIP_IRON, 1.2f, 0.6f);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Vec3 from = source.getSourcePosition();
        boolean blocked = isGuarding() && from != null && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && isInFront(from, 75);
        if (blocked && !level().isClientSide) playSound(SoundEvents.SHIELD_BLOCK, 1, 0.7f);
        return super.hurt(source, blocked ? amount * (1 - GUARD_REDUCTION) : amount);
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.STONE_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.STONE_BREAK; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.6f; }
}
