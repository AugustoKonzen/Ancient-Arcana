package com.ancientarcana.entity;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.spell.Element;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class FireballProjectile extends SpellProjectile {
    private float damage;
    private double radius;
    private int burnSeconds;

    public FireballProjectile(EntityType<? extends FireballProjectile> type, Level level) { super(type, level); }
    public FireballProjectile(Level level, LivingEntity owner) { super(ModEntities.FIREBALL.get(), level, owner); }

    public void configure(float damage, double radius, int burnSeconds) {
        this.damage = damage;
        this.radius = radius;
        this.burnSeconds = burnSeconds;
    }

    @Override
    protected void impact(ServerPlayer caster, HitResult hit) {
        if (!(level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        Vec3 pos = hit.getLocation();
        // A manual blast instead of a vanilla explosion: blocks and dropped items are never harmed.
        for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(radius),
                e -> Targeting.canHarm(caster, e) && e.getBoundingBox().distanceToSqr(pos) <= radius * radius)) {
            target.hurt(Targeting.damage(Element.FIRE, this, caster), damage);
            target.setSecondsOnFire(burnSeconds);
        }
        level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z, 2, 0.3, 0.3, 0.3, 0);
        level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 40, 0.4, 0.4, 0.4, 0.12);
        SpellFx.sound(level, pos, SoundEvents.GENERIC_EXPLODE, 0.8f, 1.4f);
    }

    @Override protected ParticleOptions trail() { return ParticleTypes.FLAME; }
}
