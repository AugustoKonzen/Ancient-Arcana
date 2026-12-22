package com.ancientarcana.entity;

import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEntities;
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

/** Projectile of the elemental creatures. Never harms blocks. */
public final class ElementalBolt extends ThrowableProjectile {
    private static final EntityDataAccessor<Integer> AFFINITY = SynchedEntityData.defineId(ElementalBolt.class, EntityDataSerializers.INT);
    private static final int LIFETIME = 60;
    private float damage;

    public ElementalBolt(EntityType<? extends ElementalBolt> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public ElementalBolt(LivingEntity owner, Affinity affinity, float damage) {
        super(ModEntities.ELEMENTAL_BOLT.get(), owner, owner.level());
        setNoGravity(true);
        entityData.set(AFFINITY, affinity.ordinal());
        this.damage = damage;
    }

    public Affinity affinity() { return Affinity.byIndex(entityData.get(AFFINITY)); }

    @Override protected void defineSynchedData() { entityData.define(AFFINITY, 0); }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) level().addParticle(affinity().particle, getX(), getY() + getBbHeight() / 2, getZ(), 0, 0, 0);
        else if (tickCount > LIFETIME) discard();
    }

    @Override
    protected boolean canHitEntity(Entity target) { return super.canHitEntity(target) && target != getOwner() && !(target instanceof ElementalCreature); }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (level().isClientSide || !(hit.getEntity() instanceof LivingEntity target)) return;
        if (target.hurt(Targeting.damage(affinity().element, this, getOwner()), damage)) affinity().afflict(target, this, 3);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(affinity().particle, getX(), getY(), getZ(), 10, 0.15, 0.15, 0.15, 0.05);
        discard();
    }
}
