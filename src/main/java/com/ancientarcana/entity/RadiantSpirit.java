package com.ancientarcana.entity;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobType;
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

import java.util.Comparator;
import java.util.EnumSet;

/** White flame with wings. Shoots from a distance and mends its companions now and then. */
public final class RadiantSpirit extends Monster implements LightCreature {
    private static final double RANGE = 14, HEAL_RANGE = 10;
    private static final int RELOAD = 50, HEAL_INTERVAL = 240;
    private static final float HEALING = 4;
    private int healing = 40;

    public RadiantSpirit(EntityType<? extends RadiantSpirit> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 20, true);
        xpReward = 5;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FLYING_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new ShootGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, LightCreature.class).setAlertOthers());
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
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.AMETHYST_BLOCK_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ALLAY_DEATH; }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && tickCount % 4 == 0) level().addParticle(ParticleTypes.END_ROD, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.01, 0);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (healing > 0) healing--;
        else if (tickCount % 10 == 0) mend();
    }

    /** Bosses are beyond its help, and the undead would be harmed by it. */
    private void mend() {
        LivingEntity ally = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(HEAL_RANGE), e -> e != this && e instanceof LightCreature && e.isAlive()
                        && e.getHealth() < e.getMaxHealth() && e.getMobType() != MobType.UNDEAD && !e.getType().is(ModTags.BOSSES) && hasLineOfSight(e))
                .stream().min(Comparator.comparingDouble(e -> e.getHealth() / e.getMaxHealth())).orElse(null);
        if (ally == null) return;
        healing = HEAL_INTERVAL;
        ally.heal(HEALING);
        ServerLevel level = (ServerLevel) level();
        SpellFx.line(level, ParticleTypes.END_ROD, getBoundingBox().getCenter(), ally.getBoundingBox().getCenter(), 0.4);
        SpellFx.around(level, ParticleTypes.HEART, ally, 4, 0);
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.4f);
    }

    private void shoot(LivingEntity target) {
        LightBolt bolt = new LightBolt(this, (float) (getAttributeValue(Attributes.ATTACK_DAMAGE) * AAConfig.LIGHT_CREATURE_POWER.get()), false);
        Vec3 to = target.getEyePosition().add(0, -0.3, 0).subtract(bolt.position());
        bolt.shoot(to.x, to.y, to.z, 0.9f, 3);
        level().addFreshEntity(bolt);
        playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 0.6f, 1.8f);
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
