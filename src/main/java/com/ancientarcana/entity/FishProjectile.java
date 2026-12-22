package com.ancientarcana.entity;

import com.ancientarcana.magic.Displacement;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.spell.Element;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A fish. It barely hurts, but it hits like a truck. */
public final class FishProjectile extends SpellProjectile implements ItemSupplier {
    private static final EntityDataAccessor<ItemStack> FISH = SynchedEntityData.defineId(FishProjectile.class, EntityDataSerializers.ITEM_STACK);
    private float damage;
    private double knockback;

    public FishProjectile(EntityType<? extends FishProjectile> type, Level level) { super(type, level); }

    public FishProjectile(Level level, LivingEntity owner, float damage, double knockback) {
        super(ModEntities.FISH.get(), level, owner);
        this.damage = damage;
        this.knockback = knockback;
        var fishes = new net.minecraft.world.item.Item[]{Items.COD, Items.SALMON, Items.TROPICAL_FISH, Items.PUFFERFISH};
        entityData.set(FISH, new ItemStack(fishes[random.nextInt(fishes.length)]));
    }

    @Override
    protected void impact(ServerPlayer caster, HitResult hit) {
        SpellFx.sound(caster.serverLevel(), hit.getLocation(), SoundEvents.SLIME_ATTACK, 1.5f, 0.7f);
        SpellFx.sound(caster.serverLevel(), hit.getLocation(), SoundEvents.COD_FLOP, 2, 1);
        caster.serverLevel().sendParticles(ParticleTypes.SPLASH, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z, 25, 0.3, 0.3, 0.3, 0.2);
        if (!(hit instanceof EntityHitResult entity) || !(entity.getEntity() instanceof LivingEntity target) || !Targeting.canHarm(caster, target)) return;
        Vec3 away = getDeltaMovement().multiply(1, 0, 1).normalize();
        target.hurt(Targeting.damage(Element.CHAOS, this, caster), damage);
        if (target.isAlive()) Displacement.launch(target, away.scale(knockback).add(0, knockback * 0.3, 0));
    }

    @Override protected void defineSynchedData() { entityData.define(FISH, new ItemStack(Items.COD)); }
    @Override public ItemStack getItem() { return entityData.get(FISH); }
    @Override protected ParticleOptions trail() { return ParticleTypes.FALLING_WATER; }
}
