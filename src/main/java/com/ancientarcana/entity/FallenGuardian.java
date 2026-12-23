package com.ancientarcana.entity;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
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

/** Empty armor that still fights. Its sword sometimes leaves a cut of light in front of it. */
public final class FallenGuardian extends SanctuaryMob {
    private static final double CUT_RANGE = 4, CUT_DAMAGE = 9;

    public FallenGuardian(EntityType<? extends FallenGuardian> type, Level level) { super(type, level, 10); }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 44).add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ARMOR, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.KNOCKBACK_RESISTANCE, 0.3).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override protected int blowInterval() { return 30; }
    @Override protected double specialRange() { return CUT_RANGE; }
    @Override protected int windupTicks() { return 14; }
    @Override protected int specialInterval() { return 160; }

    @Override
    protected void onWindup(ServerLevel level, LivingEntity target) {
        SpellFx.around(level, ParticleTypes.END_ROD, this, 15, 0.05);
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 0.6f);
    }

    @Override
    protected void special(ServerLevel level) {
        swing(InteractionHand.MAIN_HAND);
        for (LivingEntity e : Targeting.inCone(this, LivingEntity.class, CUT_RANGE, 45, SanctuaryMob::isOutsider)) burn(e, CUT_DAMAGE);
        for (int angle = -45; angle <= 45; angle += 6) {
            var p = position().add(net.minecraft.world.phys.Vec3.directionFromRotation(0, getYRot() + angle).scale(CUT_RANGE - 1)).add(0, 1, 0);
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0.02);
        }
        SpellFx.sound(level, position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.6f);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ARMOR_EQUIP_CHAIN; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.IRON_GOLEM_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.IRON_GOLEM_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 1.4f; }
}
