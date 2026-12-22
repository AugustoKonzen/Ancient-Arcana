package com.ancientarcana.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Temporary Zombie ally summoned by Raise Dead. */
public final class RaisedZombie extends Zombie implements RaisedMinion {
    private final State state = new State();

    public RaisedZombie(EntityType<? extends RaisedZombie> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    @Override public State minionState() { return state; }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(3, new ZombieAttackGoal(this, 1.15, false));
        RaisedMinion.addAllyGoals(this, goalSelector, targetSelector);
    }

    @Override
    public void equip() {
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    @Override protected boolean convertsInWater() { return false; }
    @Override protected boolean isSunSensitive() { return false; }
    @Override public boolean canBreakDoors() { return false; }

    @Override
    public void tick() {
        super.tick();
        tickMinion();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        state.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        state.load(tag);
    }

    @Override public boolean canAttack(LivingEntity target) { return !isAlly(target) && super.canAttack(target); }
    @Override public boolean isAlliedTo(Entity other) { return other instanceof LivingEntity living && isAlly(living) || super.isAlliedTo(other); }
    @Override protected boolean isSunBurnTick() { return false; }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropExperience() { return false; }
    @Override protected void dropCustomDeathLoot(net.minecraft.world.damagesource.DamageSource source, int looting, boolean byPlayer) {}
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
}
