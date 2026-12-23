package com.ancientarcana.entity;

import com.ancientarcana.effect.CorruptionEffect;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.spell.Element;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Orb of the creatures of light, or the lance of the archangel, which is larger and corrupts. Never harms blocks. */
public final class LightBolt extends ThrowableProjectile {
    private static final EntityDataAccessor<Boolean> LANCE = SynchedEntityData.defineId(LightBolt.class, EntityDataSerializers.BOOLEAN);
    private static final int LIFETIME = 60;
    private float damage;

    public LightBolt(EntityType<? extends LightBolt> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public LightBolt(LivingEntity owner, float damage, boolean lance) {
        super(ModEntities.LIGHT_BOLT.get(), owner, owner.level());
        setNoGravity(true);
        entityData.set(LANCE, lance);
        this.damage = damage;
    }

    public boolean isLance() { return entityData.get(LANCE); }

    @Override protected void defineSynchedData() { entityData.define(LANCE, false); }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) for (int i = 0; i < (isLance() ? 3 : 1); i++) level().addParticle(ParticleTypes.END_ROD, getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, 0, 0);
        else if (tickCount > LIFETIME) discard();
    }

    @Override
    protected boolean canHitEntity(Entity target) { return super.canHitEntity(target) && target != getOwner() && !(target instanceof LightCreature); }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (level().isClientSide || !(hit.getEntity() instanceof LivingEntity target)) return;
        if (target.hurt(Targeting.damage(Element.LIGHT, this, getOwner()), damage) && isLance()) CorruptionEffect.add(target, getOwner());
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), isLance() ? 30 : 10, 0.15, 0.15, 0.15, 0.08);
        discard();
    }
}
