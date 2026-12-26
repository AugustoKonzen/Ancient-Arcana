package com.ancientarcana.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Soldier of Grave Legion. It serves a player as the allies of Raise Dead do, and is gone at a fixed moment, even if nobody sees it. */
public final class SpectralWarrior extends Monster implements RaisedMinion {
    private final State state = new State();
    private long until;

    public SpectralWarrior(EntityType<? extends SpectralWarrior> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override public State minionState() { return state; }
    @Override public void equip() {}

    @Override
    public void bind(ServerPlayer owner, int lifetime, float damage, float health) {
        RaisedMinion.super.bind(owner, lifetime, damage, health);
        until = level().getGameTime() + lifetime;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, false));
        RaisedMinion.addAllyGoals(this, goalSelector, targetSelector);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && getOwnerUUID() != null) state.remainingTicks = (int) Math.min(state.remainingTicks, until - level().getGameTime() + 1);
        tickMinion();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        state.save(tag);
        tag.putLong("Until", until);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        state.load(tag);
        until = tag.getLong("Until");
    }

    /** What its owner may not or would not attack, it does not either. */
    @Override
    public boolean canAttack(LivingEntity target) {
        if (isAlly(target) || !super.canAttack(target)) return false;
        LivingEntity owner = getOwner();
        return owner == null || !owner.isAlliedTo(target) && !(owner instanceof Player a && target instanceof Player b && !a.canHarmPlayer(b));
    }

    @Override public boolean isAlliedTo(Entity other) { return other instanceof LivingEntity living && isAlly(living) || super.isAlliedTo(other); }
    @Override public MobType getMobType() { return MobType.UNDEAD; }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropExperience() { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WITHER_SKELETON_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SOUL_ESCAPE; }
}
