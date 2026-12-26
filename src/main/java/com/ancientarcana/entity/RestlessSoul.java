package com.ancientarcana.entity;

import com.ancientarcana.config.AAConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** What is left of somebody whose body is long gone. Not undead: there is nothing in it to be so. It never passes through walls. */
public final class RestlessSoul extends Monster implements LichServant {
    private static final double RANGE = 14;
    private static final int RELOAD = 50, WEAKNESS_INTERVAL = 200, WEAKNESS_TICKS = 80;
    private static final EntityDataAccessor<Boolean> SPECTRAL = SynchedEntityData.defineId(RestlessSoul.class, EntityDataSerializers.BOOLEAN);
    private final Servitude servitude = new Servitude();
    private long weakenAgain;

    public RestlessSoul(EntityType<? extends RestlessSoul> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 20, true);
        xpReward = 5;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FLYING_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new ShootGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, DarkCreature.class).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        return navigation;
    }

    @Override public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) { return true; }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.VEX_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.VEX_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.VEX_DEATH; }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && tickCount % 4 == 0) level().addParticle(ParticleTypes.SOUL, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.01, 0);
    }

    /** Takes the strength of whoever it hits, now and then. */
    void weaken(LivingEntity target) {
        if (level().getGameTime() < weakenAgain) return;
        weakenAgain = level().getGameTime() + WEAKNESS_INTERVAL;
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS_TICKS), this);
    }

    private void shoot(LivingEntity target) {
        DarkBolt bolt = new DarkBolt(this, (float) (getAttributeValue(Attributes.ATTACK_DAMAGE) * AAConfig.DARK_CREATURE_POWER.get()), null);
        Vec3 to = target.getEyePosition().add(0, -0.3, 0).subtract(bolt.position());
        bolt.shoot(to.x, to.y, to.z, 0.9f, 3);
        level().addFreshEntity(bolt);
        playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 0.6f, 0.6f);
    }

    // ------------------------------------------------------------------ servant

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SPECTRAL, false);
    }

    @Override public boolean isSpectral() { return entityData.get(SPECTRAL); }

    @Override
    public void serve(AncientLich lich) {
        servitude.bind(this, lich);
        entityData.set(SPECTRAL, true);
    }

    @Override
    public void tick() {
        super.tick();
        servitude.tick(this);
    }

    @Override protected boolean shouldDropLoot() { return !servitude.isBound() && super.shouldDropLoot(); }
    @Override public boolean shouldDropExperience() { return !servitude.isBound() && super.shouldDropExperience(); }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        servitude.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        servitude.load(tag);
        entityData.set(SPECTRAL, servitude.isBound());
    }

    private final class ShootGoal extends Goal {
        private int reload = 30, reposition;

        ShootGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { getNavigation().stop(); }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            boolean visible = getSensing().hasLineOfSight(target);
            if (--reposition <= 0) {
                reposition = 15 + random.nextInt(15);
                if (!visible || distanceTo(target) > RANGE - 4) {
                    getNavigation().moveTo(target, 1.1);
                } else {
                    double angle = Math.atan2(getZ() - target.getZ(), getX() - target.getX()) + (random.nextDouble() - 0.5) * 1.6;
                    getNavigation().moveTo(target.getX() + Math.cos(angle) * 6, target.getY() + 1 + random.nextDouble() * 1.5, target.getZ() + Math.sin(angle) * 6, 1);
                }
            }
            if (--reload <= 0 && visible && distanceTo(target) <= RANGE) {
                reload = RELOAD;
                shoot(target);
            }
        }
    }
}
