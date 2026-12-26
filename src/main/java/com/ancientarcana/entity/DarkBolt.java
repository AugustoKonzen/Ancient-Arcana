package com.ancientarcana.entity;

import com.ancientarcana.effect.SoulFrailtyEffect;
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

import javax.annotation.Nullable;
import java.util.Set;
import java.util.UUID;

/** Soul thrown by the creatures of the crypt; those of the lich are larger and leave the target frail. Never harms blocks. */
public final class DarkBolt extends ThrowableProjectile {
    private static final EntityDataAccessor<Boolean> LARGE = SynchedEntityData.defineId(DarkBolt.class, EntityDataSerializers.BOOLEAN);
    private static final int LIFETIME = 60;
    private float damage;
    /** Whoever was already reached by this volley, so that all of it counts as one; null for bolts that curse nobody. */
    @Nullable private Set<UUID> struck;

    public DarkBolt(EntityType<? extends DarkBolt> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public DarkBolt(LivingEntity owner, float damage, @Nullable Set<UUID> struck) {
        super(ModEntities.DARK_BOLT.get(), owner, owner.level());
        setNoGravity(true);
        entityData.set(LARGE, struck != null);
        this.damage = damage;
        this.struck = struck;
    }

    public boolean isLarge() { return entityData.get(LARGE); }

    @Override protected void defineSynchedData() { entityData.define(LARGE, false); }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) for (int i = 0; i < (isLarge() ? 3 : 1); i++) level().addParticle(i == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.WITCH, getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, 0, 0);
        else if (tickCount > LIFETIME) discard();
    }

    @Override
    protected boolean canHitEntity(Entity target) { return super.canHitEntity(target) && target != getOwner() && !(target instanceof DarkCreature); }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (level().isClientSide || !(hit.getEntity() instanceof LivingEntity target) || !target.hurt(Targeting.damage(Element.DARKNESS, this, getOwner()), damage)) return;
        if (struck != null && struck.add(target.getUUID())) SoulFrailtyEffect.add(target, getOwner());
        if (getOwner() instanceof RestlessSoul soul) soul.weaken(target);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.SCULK_SOUL, getX(), getY(), getZ(), isLarge() ? 12 : 5, 0.15, 0.15, 0.15, 0.04);
        discard();
    }
}
