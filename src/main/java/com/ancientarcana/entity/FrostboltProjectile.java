package com.ancientarcana.entity;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.spell.Element;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class FrostboltProjectile extends SpellProjectile {
    private float damage;
    private int slowTicks;
    private int maxLevel = 1;

    public FrostboltProjectile(EntityType<? extends FrostboltProjectile> type, Level level) { super(type, level); }
    public FrostboltProjectile(Level level, LivingEntity owner) { super(ModEntities.FROSTBOLT.get(), level, owner); }

    public void configure(float damage, int slowTicks, int maxLevel) {
        this.damage = damage;
        this.slowTicks = slowTicks;
        this.maxLevel = maxLevel;
    }

    @Override
    protected void impact(ServerPlayer caster, HitResult hit) {
        if (!(level() instanceof ServerLevel level)) return;
        if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity target && Targeting.canHarm(caster, target)) {
            target.hurt(Targeting.damage(Element.ICE, this, caster), damage);
            MobEffectInstance current = target.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            // Each hit while still slowed adds one level, up to the limit.
            int amplifier = current == null ? 0 : Math.max(current.getAmplifier(), Math.min(current.getAmplifier() + 1, maxLevel - 1));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, amplifier), caster);
        }
        Vec3 pos = hit.getLocation();
        level.sendParticles(ParticleTypes.SNOWFLAKE, pos.x, pos.y, pos.z, 30, 0.2, 0.2, 0.2, 0.1);
        SpellFx.sound(level, pos, SoundEvents.GLASS_BREAK, 0.8f, 1.3f);
    }

    @Override protected ParticleOptions trail() { return ParticleTypes.SNOWFLAKE; }
}
