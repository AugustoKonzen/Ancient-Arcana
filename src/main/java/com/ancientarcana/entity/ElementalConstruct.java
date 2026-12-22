package com.ancientarcana.entity;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;

/** Walking statue of arcane stone. Besides its fists it has a special attack, announced by raising both arms. */
public abstract class ElementalConstruct extends Monster implements ElementalCreature {
    private static final EntityDataAccessor<Integer> AFFINITY = SynchedEntityData.defineId(ElementalConstruct.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CHARGING = SynchedEntityData.defineId(ElementalConstruct.class, EntityDataSerializers.BOOLEAN);
    protected int windup, cooldown = 60;
    private float raised, raisedBefore;

    protected ElementalConstruct(EntityType<? extends ElementalConstruct> type, Level level) { super(type, level); }

    /** Distance at which the special attack is worth starting. */
    protected abstract double specialRange();
    protected abstract int windupTicks();
    protected abstract int cooldownTicks();
    protected abstract void special(ServerLevel level);

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(AFFINITY, 0);
        entityData.define(CHARGING, false);
    }

    @Override public Affinity affinity() { return Affinity.byIndex(entityData.get(AFFINITY)); }
    public void setAffinity(Affinity affinity) { entityData.set(AFFINITY, affinity.ordinal()); }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, ElementalWisp.class, ElementalConstruct.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (windup > 0) {
            getNavigation().stop();
            if (--windup == 0) {
                entityData.set(CHARGING, false);
                cooldown = cooldownTicks();
                special((ServerLevel) level());
            }
            return;
        }
        LivingEntity target = getTarget();
        if (cooldown > 0) cooldown--;
        else if (target != null && distanceTo(target) <= specialRange() && hasLineOfSight(target)) {
            windup = Math.max(1, windupTicks());
            entityData.set(CHARGING, true);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide) return;
        raisedBefore = raised;
        raised = Mth.clamp(raised + (entityData.get(CHARGING) ? 0.12f : -0.25f), 0, 1);
        if (random.nextInt(4) == 0) level().addParticle(affinity().particle, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.02, 0);
    }

    /** 0: arms down, 1: arms up, about to strike. */
    public float raisedArms(float partialTick) { return Mth.lerp(partialTick, raisedBefore, raised); }

    protected static float scaled(double damage) { return (float) (damage * AAConfig.CREATURE_POWER.get()); }

    /** Expanding wave around the feet; jumping avoids it when it runs along the ground. */
    protected void wave(ServerLevel level, Affinity affinity, double radius, double damage, boolean ground, double push) {
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 2, radius),
                e -> !(e instanceof ElementalCreature) && e.isAlive() && (!ground || e.onGround()) && distanceTo(e) <= radius + getBbWidth() / 2)) {
            if (!target.hurt(Targeting.damage(affinity.element, this, this), scaled(damage))) continue;
            affinity.afflict(target, this, 3);
            Affinity.push(target, this, push, 0.35);
        }
        for (double r = 1; r <= radius; r += 1) SpellFx.ring(level, affinity.particle, position().add(0, 0.2, 0), r, (int) (r * 10));
        SpellFx.sound(level, position(), SoundEvents.GENERIC_EXPLODE, 0.8f, 0.7f);
    }

    @Override public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) { return true; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.DEEPSLATE_BRICKS_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.DEEPSLATE_BRICKS_BREAK; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Affinity", affinity().getSerializedName());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        for (Affinity affinity : Affinity.values()) if (affinity.getSerializedName().equals(tag.getString("Affinity"))) setAffinity(affinity);
    }
}
