package com.ancientarcana.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.UUID;

/** Behaviour shared by the temporary allies of Raise Dead. */
public interface RaisedMinion extends OwnableEntity {
    /** Mutable state kept by each implementation. */
    final class State {
        @Nullable UUID owner;
        int remainingTicks = 1200;

        void save(CompoundTag tag) {
            if (owner != null) tag.putUUID("Owner", owner);
            tag.putInt("RemainingTicks", remainingTicks);
        }

        void load(CompoundTag tag) {
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            remainingTicks = tag.getInt("RemainingTicks");
        }
    }

    State minionState();

    @Nullable
    @Override
    default UUID getOwnerUUID() {
        // Mob constructors may ask before the subclass fields exist.
        return minionState() == null ? null : minionState().owner;
    }

    /** Equipment given when summoned. */
    void equip();

    default void bind(ServerPlayer owner, int lifetime, float damage, float health) {
        Mob self = (Mob) this;
        minionState().owner = owner.getUUID();
        minionState().remainingTicks = lifetime;
        self.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        self.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
        self.setHealth(health);
        self.setCanPickUpLoot(false);
        self.setPersistenceRequired();
        equip();
    }

    /** Counts down the lifetime. */
    default void tickMinion() {
        Mob self = (Mob) this;
        if (!(self.level() instanceof ServerLevel level) || !self.isAlive()) return;
        if (--minionState().remainingTicks <= 0) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, self.getX(), self.getY(0.5), self.getZ(), 20, 0.3, 0.6, 0.3, 0.02);
            self.discard();
        }
    }

    default boolean isAlly(@Nullable LivingEntity other) {
        UUID owner = getOwnerUUID();
        if (other == null || owner == null) return false;
        return owner.equals(other.getUUID()) || other instanceof OwnableEntity owned && owner.equals(owned.getOwnerUUID());
    }

    static <T extends PathfinderMob & RaisedMinion> void addAllyGoals(T mob, GoalSelector goals, GoalSelector targets) {
        goals.addGoal(1, new FloatGoal(mob));
        goals.addGoal(5, new FollowGoal<>(mob));
        goals.addGoal(7, new WaterAvoidingRandomStrollGoal(mob, 0.8));
        goals.addGoal(8, new LookAtPlayerGoal(mob, Player.class, 8));
        goals.addGoal(8, new RandomLookAroundGoal(mob));
        targets.addGoal(1, new DefendOwnerGoal<>(mob));
        targets.addGoal(2, new HurtByTargetGoal(mob, RaisedMinion.class));
        targets.addGoal(3, new NearestAttackableTargetGoal<>(mob, Mob.class, 10, true, false, e -> e instanceof Enemy && !mob.isAlly(e)));
    }

    /** Attacks whoever hurt the owner, or whoever the owner attacked. */
    final class DefendOwnerGoal<T extends PathfinderMob & RaisedMinion> extends TargetGoal {
        private final T minion;
        @Nullable private LivingEntity candidate;

        DefendOwnerGoal(T minion) {
            super(minion, false);
            this.minion = minion;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            LivingEntity owner = minion.getOwner();
            if (owner == null) return false;
            for (LivingEntity other : new LivingEntity[]{owner.getLastHurtByMob(), owner.getLastHurtMob()}) {
                if (other != null && other.isAlive() && !minion.isAlly(other) && other != minion.getTarget()
                        && canAttack(other, TargetingConditions.forCombat().ignoreLineOfSight())) {
                    candidate = other;
                    return true;
                }
            }
            return false;
        }

        @Override
        public void start() {
            minion.setTarget(candidate);
            super.start();
        }
    }

    /** Walks back to the owner, teleporting when too far away. */
    final class FollowGoal<T extends PathfinderMob & RaisedMinion> extends Goal {
        private final T minion;
        private int recalculate;

        FollowGoal(T minion) {
            this.minion = minion;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity owner = minion.getOwner();
            return owner != null && !owner.isSpectator() && minion.getTarget() == null && minion.distanceToSqr(owner) > 64;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity owner = minion.getOwner();
            return owner != null && minion.getTarget() == null && minion.distanceToSqr(owner) > 9;
        }

        @Override public void start() { recalculate = 0; }
        @Override public void stop() { minion.getNavigation().stop(); }

        @Override
        public void tick() {
            LivingEntity owner = minion.getOwner();
            if (owner == null || --recalculate > 0) return;
            recalculate = 10;
            minion.getLookControl().setLookAt(owner);
            if (minion.distanceToSqr(owner) > 400 && owner.onGround()) {
                minion.moveTo(owner.getX(), owner.getY(), owner.getZ(), minion.getYRot(), 0);
                minion.getNavigation().stop();
            } else {
                minion.getNavigation().moveTo(owner, 1.25);
            }
        }
    }
}
