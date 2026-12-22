package com.ancientarcana.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Temporary Skeleton ally summoned by Raise Dead. */
public final class RaisedSkeleton extends Skeleton implements RaisedMinion {
    private final State state = new State();

    public RaisedSkeleton(EntityType<? extends RaisedSkeleton> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    @Override public State minionState() { return state; }

    @Override
    protected void registerGoals() {
        RaisedMinion.addAllyGoals(this, goalSelector, targetSelector);
    }

    @Override
    public void equip() {
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    @Override protected void doFreezeConversion() {}

    /** Arrows follow the configured minion damage instead of the vanilla bow values. */
    @Override
    protected AbstractArrow getArrow(ItemStack ammo, float distanceFactor) {
        AbstractArrow arrow = super.getArrow(ammo, distanceFactor);
        // Arrow damage is multiplied by its speed (about 1.6 for skeletons).
        arrow.setBaseDamage(getAttributeValue(Attributes.ATTACK_DAMAGE) / 1.6);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        return arrow;
    }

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
