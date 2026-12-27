package com.ancientarcana.entity;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.spell.Element;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Armor of citadel stone with nobody inside. Its guard covers the front for a moment, and never completely. */
public final class AstralSentinel extends CitadelMob {
    private static final double SLASH_REACH = 5, SLASH_DAMAGE = 17;
    private static final float GUARD_REDUCTION = 0.3f;
    private static final int WINDUP = 14, GUARD_TICKS = 40, GUARD_INTERVAL = 280;

    private int guard, guardRest = 60;

    public AstralSentinel(EntityType<? extends AstralSentinel> type, Level level) {
        super(type, level, 18);
        setMaxUpStep(1);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 85).add(Attributes.ATTACK_DAMAGE, 14).add(Attributes.ARMOR, 10).add(Attributes.ARMOR_TOUGHNESS, 2)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.KNOCKBACK_RESISTANCE, 0.3).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override protected int blowInterval() { return 30; }
    @Override protected double specialRange() { return SLASH_REACH - 0.5; }
    @Override protected int windupTicks() { return WINDUP; }
    @Override protected int specialInterval() { return 140 - WINDUP; }
    @Override protected void onWindup(ServerLevel level, LivingEntity target) { playSound(SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.5f); }

    @Override
    protected void special(ServerLevel level) {
        for (LivingEntity e : outsiders(SLASH_REACH, 1)) if (isInFront(e.position(), 50)) strike(e, Element.ARCANE, SLASH_DAMAGE);
        Vec3 facing = Vec3.directionFromRotation(0, yBodyRot);
        for (int i = -5; i <= 5; i++) SpellFx.line(level, ParticleTypes.END_ROD, position().add(0, 1.3, 0).add(facing.yRot(i * 0.17f).scale(2)), position().add(0, 1.3, 0).add(facing.yRot(i * 0.17f).scale(SLASH_REACH)), 1);
        swing(InteractionHand.MAIN_HAND);
        SpellFx.sound(level, position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.6f);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (guardRest > 0) guardRest--;
        if (guard > 0) {
            if (--guard == 0) pose(Pose.NONE);
        } else if (guardRest == 0 && isPose(Pose.NONE) && getTarget() != null && distanceTo(getTarget()) < 12) {
            guard = GUARD_TICKS;
            guardRest = GUARD_INTERVAL;
            pose(Pose.GUARD);
            playSound(SoundEvents.DEEPSLATE_PLACE, 1.5f, 0.6f);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Vec3 from = source.getSourcePosition();
        boolean covered = isGuarding() && from != null && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && isInFront(from, 75);
        return super.hurt(source, covered ? amount * (1 - GUARD_REDUCTION) : amount);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.AMETHYST_BLOCK_CHIME; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.DEEPSLATE_BRICKS_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.IRON_GOLEM_DEATH; }
}
