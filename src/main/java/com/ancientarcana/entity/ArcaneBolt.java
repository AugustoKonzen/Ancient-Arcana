package com.ancientarcana.entity;

import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.spell.Element;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import javax.annotation.Nullable;

/** What the creatures of the convergence throw, of any of the schools or of all of them. Never harms blocks. */
public final class ArcaneBolt extends ThrowableProjectile {
    private static final EntityDataAccessor<Integer> ELEMENT = SynchedEntityData.defineId(ArcaneBolt.class, EntityDataSerializers.INT);
    private static final int LIFETIME = 50;

    private float damage;
    /** Left on whoever it wounds. */
    @Nullable private MobEffectInstance effect;

    public ArcaneBolt(EntityType<? extends ArcaneBolt> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public ArcaneBolt(LivingEntity owner, Element element, float damage) {
        super(ModEntities.ARCANE_BOLT.get(), owner, owner.level());
        setNoGravity(true);
        entityData.set(ELEMENT, element.ordinal());
        this.damage = damage;
    }

    public ArcaneBolt leaving(MobEffectInstance effect) {
        this.effect = effect;
        return this;
    }

    public Element element() { return Element.values()[Math.floorMod(entityData.get(ELEMENT), Element.values().length)]; }

    /** By which the attacks of these creatures are told apart. */
    public static int color(Element element) {
        return switch (element) {
            case FIRE -> 0xFF7A2A;
            case ICE -> 0x8FE3FF;
            case LIGHTNING -> 0xFFF27A;
            case EARTH -> 0xB98A5A;
            case WIND -> 0xD8F5E8;
            case LIGHT -> 0xFFE9A8;
            case DARKNESS -> 0x7A2FD0;
            default -> 0xC79BFF;
        };
    }

    public static ParticleOptions particle(Element element) {
        return switch (element) {
            case FIRE -> ParticleTypes.FLAME;
            case ICE -> ParticleTypes.SNOWFLAKE;
            case LIGHTNING -> ParticleTypes.ELECTRIC_SPARK;
            case EARTH -> new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState());
            case WIND -> ParticleTypes.CLOUD;
            case LIGHT -> ParticleTypes.END_ROD;
            case DARKNESS -> ParticleTypes.SOUL_FIRE_FLAME;
            default -> ParticleTypes.WITCH;
        };
    }

    @Override protected void defineSynchedData() { entityData.define(ELEMENT, Element.ARCANE.ordinal()); }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) for (int i = 0; i < 2; i++) level().addParticle(particle(element()), getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, 0, 0);
        else if (tickCount > LIFETIME) discard();
    }

    @Override protected boolean canHitEntity(Entity target) { return super.canHitEntity(target) && target != getOwner() && !(target instanceof ArcaneCreature); }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (level().isClientSide || !(hit.getEntity() instanceof LivingEntity target) || !target.hurt(Targeting.damage(element(), this, getOwner()), damage)) return;
        if (effect != null) target.addEffect(new MobEffectInstance(effect), getOwner());
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(particle(element()), getX(), getY(), getZ(), 10, 0.15, 0.15, 0.15, 0.05);
        discard();
    }
}
