package com.ancientarcana.entity;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Straight-flying spell projectile that vanishes after its range. */
public abstract class SpellProjectile extends ThrowableProjectile {
    private int lifetime = 200;

    protected SpellProjectile(EntityType<? extends SpellProjectile> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    protected SpellProjectile(EntityType<? extends SpellProjectile> type, Level level, LivingEntity owner) {
        super(type, owner, level);
        setNoGravity(true);
    }

    public void launch(Vec3 direction, double speed, double range) {
        shoot(direction.x, direction.y, direction.z, (float) speed, 0);
        lifetime = Math.max(1, (int) Math.ceil(range / speed));
    }

    protected abstract void impact(ServerPlayer caster, HitResult hit);
    protected abstract ParticleOptions trail();

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            for (int i = 0; i < 3; i++) {
                level().addParticle(trail(), getRandomX(0.8), getRandomY(), getRandomZ(0.8), 0, 0.01, 0);
            }
        } else if (tickCount > lifetime) {
            discard();
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level().isClientSide) return;
        if (getOwner() instanceof ServerPlayer caster) impact(caster, hit);
        discard();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        // Own projectiles pass through the caster's allies.
        if (target instanceof RaisedMinion minion && getOwner() != null && getOwner().getUUID().equals(minion.getOwnerUUID())) return false;
        return super.canHitEntity(target) && target != getOwner();
    }

    @Override protected void defineSynchedData() {}
}
