package com.ancientarcana.entity;

import com.ancientarcana.magic.SpellFx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Skeleton that still wears the armor it was buried in. Its raised blade means a wide cut of shadow. */
public final class CryptKnight extends CryptMob implements LichServant {
    private static final EntityDataAccessor<Boolean> SPECTRAL = SynchedEntityData.defineId(CryptKnight.class, EntityDataSerializers.BOOLEAN);
    private static final double CUT_RANGE = 4, CUT_DAMAGE = 10, HALF_ANGLE = 55;
    private static final int WINDUP = 16;
    private final Servitude servitude = new Servitude();

    public CryptKnight(EntityType<? extends CryptKnight> type, Level level) { super(type, level, 10); }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 46).add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ARMOR, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.KNOCKBACK_RESISTANCE, 0.3).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SPECTRAL, false);
    }

    @Override protected int blowInterval() { return 30; }
    @Override protected double specialRange() { return CUT_RANGE; }
    @Override protected int windupTicks() { return WINDUP; }
    @Override protected int specialInterval() { return 160 - WINDUP; }

    @Override protected void onWindup(ServerLevel level, LivingEntity target) { playSound(SoundEvents.ARMOR_EQUIP_NETHERITE, 1.2f, 0.6f); }

    @Override
    protected void special(ServerLevel level) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(CUT_RANGE, 1, CUT_RANGE), DarkCreature::isOutsider)) {
            if (e.position().subtract(position()).horizontalDistance() <= CUT_RANGE + e.getBbWidth() / 2 && isInFront(e.position(), HALF_ANGLE) && hasLineOfSight(e)) blight(e, CUT_DAMAGE);
        }
        for (double r = 1.5; r <= CUT_RANGE; r += 0.8) for (int angle = -50; angle <= 50; angle += 10) {
            Vec3 p = position().add(Vec3.directionFromRotation(0, yBodyRot + angle).scale(r)).add(0, 1.1, 0);
            level.sendParticles(ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
        }
        SpellFx.sound(level, position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.6f);
    }

    // ------------------------------------------------------------------ servant

    @Override public boolean isSpectral() { return entityData.get(SPECTRAL); }
    @Override protected double power() { return servitude.power(); }

    @Override
    public void serve(AncientLich lich) {
        servitude.bind(this, lich);
        entityData.set(SPECTRAL, true);
    }

    @Override
    public void tick() {
        super.tick();
        servitude.tick(this);
    }

    @Override protected boolean shouldDropLoot() { return !servitude.isBound() && super.shouldDropLoot(); }
    @Override public boolean shouldDropExperience() { return !servitude.isBound() && super.shouldDropExperience(); }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        servitude.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        servitude.load(tag);
        entityData.set(SPECTRAL, servitude.isBound());
    }
}
