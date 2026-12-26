package com.ancientarcana.entity;

import com.ancientarcana.magic.SpellFx;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Heap of bones and tombstones that learned to walk. Its wall of ribs only covers the front, and never completely. */
public final class BoneColossus extends CryptMob {
    private static final double SLAM_RADIUS = 4, SLAM_DAMAGE = 13;
    private static final float GUARD_REDUCTION = 0.3f;
    private static final int GUARD_TICKS = 60, GUARD_INTERVAL = 280 - GUARD_TICKS;
    private int guard, guardRest = 100;

    public BoneColossus(EntityType<? extends BoneColossus> type, Level level) {
        super(type, level, 18);
        setMaxUpStep(1);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 85).add(Attributes.ATTACK_DAMAGE, 12).add(Attributes.ARMOR, 12)
                .add(Attributes.MOVEMENT_SPEED, 0.19).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.ATTACK_KNOCKBACK, 0.8).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override protected int blowInterval() { return 40; }
    @Override protected double specialRange() { return SLAM_RADIUS; }
    @Override protected int windupTicks() { return 20; }
    @Override protected int specialInterval() { return 180; }

    @Override
    protected void onWindup(ServerLevel level, LivingEntity target) {
        level.addFreshEntity(SpellVisual.rift(level, position(), windupTicks(), (float) SLAM_RADIUS * 2));
        playSound(SoundEvents.RAVAGER_ROAR, 0.8f, 0.6f);
    }

    @Override
    protected void special(ServerLevel level) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SLAM_RADIUS, 1.5, SLAM_RADIUS), DarkCreature::isOutsider)) {
            if (e.position().subtract(position()).horizontalDistance() <= SLAM_RADIUS + e.getBbWidth() / 2 && hasLineOfSight(e)) blight(e, SLAM_DAMAGE);
        }
        var bones = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());
        for (double r = 1; r <= SLAM_RADIUS; r++) SpellFx.ring(level, bones, position().add(0, 0.2, 0), r, (int) (r * 12));
        SpellFx.sound(level, position(), SoundEvents.GENERIC_EXPLODE, 0.8f, 0.7f);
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
            playSound(SoundEvents.BONE_BLOCK_PLACE, 1.5f, 0.6f);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Vec3 from = source.getSourcePosition();
        boolean covered = isGuarding() && from != null && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && isInFront(from, 75);
        if (covered && !level().isClientSide) playSound(SoundEvents.BONE_BLOCK_HIT, 1, 0.7f);
        return super.hurt(source, covered ? amount * (1 - GUARD_REDUCTION) : amount);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SKELETON_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.BONE_BLOCK_BREAK; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SKELETON_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.5f; }
}
