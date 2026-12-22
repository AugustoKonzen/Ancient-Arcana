package com.ancientarcana.entity;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.elemental.Affinity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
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

/** Small floating spirit that keeps its distance and shoots. Each affinity is an entity type of its own. */
public final class ElementalWisp extends Monster implements ElementalCreature {
    private static final double RANGE = 16;
    private final Affinity affinity;

    public ElementalWisp(EntityType<? extends ElementalWisp> type, Level level, Affinity affinity) {
        super(type, level);
        this.affinity = affinity;
        this.moveControl = new FlyingMoveControl(this, 20, true);
        this.xpReward = 5;
        setNoGravity(true);
    }

    /** Air throws more than it wounds, earth endures and lightning hits hardest. */
    public static AttributeSupplier.Builder createAttributes(Affinity affinity) {
        double[] healthDamage = switch (affinity) {
            case FIRE -> new double[]{14, 4};
            case ICE -> new double[]{14, 3};
            case AIR -> new double[]{12, 1.5};
            case EARTH -> new double[]{28, 4};
            case LIGHTNING -> new double[]{12, 6};
        };
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, healthDamage[0]).add(Attributes.ATTACK_DAMAGE, healthDamage[1])
                .add(Attributes.ARMOR, affinity == Affinity.EARTH ? 6 : 0).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FLYING_SPEED, 0.6).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override public Affinity affinity() { return affinity; }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new ShootGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, ElementalWisp.class, ElementalConstruct.class).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        return navigation;
    }

    /** The temple is lit by its own runes, so darkness is not asked for. */
    @Override public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) { return true; }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.AMETHYST_BLOCK_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.AMETHYST_BLOCK_BREAK; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.6f; }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && tickCount % 3 == 0) level().addParticle(affinity.particle, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.01, 0);
    }

    private void shoot(LivingEntity target) {
        ElementalBolt bolt = new ElementalBolt(this, affinity, (float) (getAttributeValue(Attributes.ATTACK_DAMAGE) * AAConfig.CREATURE_POWER.get()));
        Vec3 to = target.getEyePosition().add(0, -0.3, 0).subtract(bolt.position());
        bolt.shoot(to.x, to.y, to.z, affinity == Affinity.LIGHTNING ? 1.3f : 0.9f, 3);
        level().addFreshEntity(bolt);
        playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 0.6f, 1.6f);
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
                    getNavigation().moveTo(target.getX() + Math.cos(angle) * 7, target.getY() + 1.5 + random.nextDouble() * 2, target.getZ() + Math.sin(angle) * 7, 1);
                }
            }
            if (--reload <= 0 && visible && distanceTo(target) < RANGE) {
                reload = 40 + random.nextInt(20);
                shoot(target);
            }
        }
    }
}
