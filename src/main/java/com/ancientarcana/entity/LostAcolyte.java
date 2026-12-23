package com.ancientarcana.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Priest who never stopped praying. Undead, unlike the rest. */
public final class LostAcolyte extends SanctuaryMob {
    private static final double BOLT_DAMAGE = 6;
    private static final int WINDUP = 12;

    public LostAcolyte(EntityType<? extends LostAcolyte> type, Level level) { super(type, level, 7); }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.ARMOR, 2)
                .add(Attributes.MOVEMENT_SPEED, 0.23).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override public MobType getMobType() { return MobType.UNDEAD; }
    @Override protected int blowInterval() { return 20; }
    @Override protected double specialRange() { return 14; }
    @Override protected int windupTicks() { return WINDUP; }
    /** Three seconds from one bolt to the next. */
    @Override protected int specialInterval() { return 60 - WINDUP; }

    @Override protected void onWindup(ServerLevel level, LivingEntity target) { playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 0.6f, 1.5f); }

    @Override
    protected void special(ServerLevel level) {
        LivingEntity target = getTarget();
        if (target == null) return;
        LightBolt bolt = new LightBolt(this, scaled(BOLT_DAMAGE), false);
        Vec3 to = target.getEyePosition().add(0, -0.3, 0).subtract(bolt.position());
        bolt.shoot(to.x, to.y, to.z, 0.9f, 3);
        level.addFreshEntity(bolt);
        level.sendParticles(ParticleTypes.END_ROD, getX(), getEyeY(), getZ(), 6, 0.3, 0.3, 0.3, 0.02);
        playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 0.8f, 1.2f);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.HUSK_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.HUSK_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.HUSK_DEATH; }
}
