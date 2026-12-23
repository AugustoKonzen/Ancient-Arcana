package com.ancientarcana.entity;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.effect.CorruptionEffect;
import com.ancientarcana.magic.Ground;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.SpellScheduler;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.registry.ModParticles;
import com.ancientarcana.spell.Element;
import com.ancientarcana.worldgen.SanctuaryData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Boss of the Ruined Sanctuary. It does one thing at a time, always announced, and rests between special attacks. It walks
 * most of the time and flies low now and then. Nothing it can be hurt with ever stops working, and it follows wherever it is led.
 */
public final class FallenArchangel extends Monster implements LightCreature {
    /** @param cooldown least ticks between two of them; @param length ticks it is busy; @param warning ticks before the blow */
    public enum Action {
        NONE(0, 0, 0), SLASH(32, 14, 8), LANCE(120, 20, 16), PILLARS(200, 24, 24), SWEEP(160, 22, 16), BEAM(240, 60, 20), RECOVERY(700, 60, 0), BARRIER(440, 0, 0);

        final int cooldown, length, warning;

        Action(int cooldown, int length, int warning) {
            this.cooldown = cooldown;
            this.length = length;
            this.warning = warning;
        }
    }

    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(FallenArchangel.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(FallenArchangel.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BARRIER = SynchedEntityData.defineId(FallenArchangel.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> UNBOUND = SynchedEntityData.defineId(FallenArchangel.class, EntityDataSerializers.BOOLEAN);

    private static final double SLASH_REACH = 3.5, PILLAR_RADIUS = 2.5, PILLAR_DISTANCE = 5.2, SWEEP_RADIUS = 5, BEAM_RANGE = 22, HOVER = 3;
    private static final double LANCE_DAMAGE = 14, PILLAR_DAMAGE = 18, SWEEP_DAMAGE = 10, BEAM_DAMAGE = 6;
    private static final int LANCE_LOCK = 10, BEAM_PULSE = 10, BARRIER_TICKS = 80, GAP = 30, REACTION = 12;
    /** Degrees the beam turns in a tick. */
    private static final float BEAM_TURN = 1.4f, BARRIER_REDUCTION = 0.35f;
    private static final double RECOVERY = 0.04, HASTE = 1.15;
    /** Its bar is not seen from the nave, but whoever it fights sees it from farther. */
    private static final int BAR_RANGE = 30, FIGHT_RANGE = 64;

    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
    private final int[] cooldowns = new int[Action.values().length];
    private int actionTicks, gap = 40, barrierTicks, flightTicks, stuck, unreachable;
    private boolean slashNext;
    /** Healing left in the current recovery. */
    private float recovery;
    private Vec3 aim = Vec3.ZERO;
    /** Sanctuary whose altar waits for its death; null for those summoned elsewhere. */
    @Nullable private BlockPos sanctuary;
    // Client: how far the wings are open, and the raised sword.
    private float wings, wingsBefore, raised, raisedBefore;

    public FallenArchangel(EntityType<? extends FallenArchangel> type, Level level) {
        super(type, level);
        setMaxUpStep(1);
        xpReward = 300;
        flightTicks = -200;
        cooldowns[Action.RECOVERY.ordinal()] = 200;
        cooldowns[Action.BARRIER.ordinal()] = 120;
        setPersistenceRequired();
    }

    /** Health, armor and resistance to knockback are those of The Primordial. */
    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 400).add(Attributes.ATTACK_DAMAGE, 12).add(Attributes.ARMOR, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION, 0);
        entityData.define(FLYING, false);
        entityData.define(BARRIER, false);
        entityData.define(UNBOUND, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new ChaseGoal());
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, LightCreature.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public void setSanctuary(BlockPos origin) { sanctuary = origin.immutable(); }

    public Action action() { return Action.values()[Math.floorMod(entityData.get(ACTION), Action.values().length)]; }
    public boolean isFlyingLow() { return entityData.get(FLYING); }
    public boolean hasBarrier() { return entityData.get(BARRIER); }
    /** Second phase; it never goes back. */
    public boolean isUnbound() { return entityData.get(UNBOUND); }

    // ------------------------------------------------------------------ choosing

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (!isUnbound() && getHealth() <= getMaxHealth() / 2) unbind(level);
        for (int i = 0; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (gap > 0) gap--;
        if (barrierTicks > 0 && --barrierTicks == 0) entityData.set(BARRIER, false);
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || target.level() != level())) setTarget(target = null);

        if (action() != Action.NONE) {
            perform(level, action(), ++actionTicks, target);
            if (actionTicks >= action().length) finish();
        } else if (target != null) choose(target);
        fly(target);
    }

    private boolean isReady(Action action) { return cooldowns[action.ordinal()] <= 0; }

    /** Forces an attack, for the tests. */
    public void begin(Action action) {
        int cooldown = action.cooldown;
        if (isUnbound() && action != Action.RECOVERY && action != Action.SLASH) cooldown = (int) Math.round(cooldown / HASTE);
        cooldowns[action.ordinal()] = cooldown;
        if (action == Action.BARRIER) {
            barrierTicks = BARRIER_TICKS;
            entityData.set(BARRIER, true);
            playSound(SoundEvents.BEACON_ACTIVATE, 2, 1.3f);
            gap = Math.max(gap, REACTION);
            return;
        }
        actionTicks = 0;
        if (action == Action.RECOVERY) recovery = (float) (getMaxHealth() * RECOVERY);
        entityData.set(ACTION, action.ordinal());
        getNavigation().stop();
    }

    /** Chooses nothing for a while and stays on the ground, for the tests. */
    public void pause() {
        gap = 20;
        cooldowns[Action.SLASH.ordinal()] = Math.max(20, cooldowns[Action.SLASH.ordinal()]);
        flightTicks = -20;
        unreachable = 0;
    }

    private void finish() {
        Action done = action();
        entityData.set(ACTION, 0);
        actionTicks = 0;
        if (done == Action.SLASH) return;
        gap = isUnbound() ? (int) Math.round(GAP / HASTE) : GAP;
        if (done == Action.SWEEP && isUnbound()) {
            slashNext = random.nextBoolean();
            cooldowns[Action.SLASH.ordinal()] = REACTION;
        }
    }

    private void choose(LivingEntity target) {
        double distance = distanceTo(target);
        boolean visible = hasLineOfSight(target), close = distance <= SLASH_REACH + target.getBbWidth() / 2;
        if (close && visible && isReady(Action.SLASH) && !isFlyingLow() && (slashNext || gap > 0 || random.nextInt(4) != 0)) {
            slashNext = false;
            begin(Action.SLASH);
            return;
        }
        if (gap > 0 || !visible) return;
        List<Action> ready = new ArrayList<>();
        if (distance <= SWEEP_RADIUS && !isFlyingLow()) add(ready, Action.SWEEP);
        if (distance > 4 && distance < 30) add(ready, Action.LANCE);
        if (distance < 24) add(ready, Action.PILLARS);
        if (distance > 3 && distance < BEAM_RANGE - 2) add(ready, Action.BEAM);
        if (hurtTime > 0) add(ready, Action.BARRIER);
        if (getHealth() < getMaxHealth() * 0.7 && distance > 5 && !isFlyingLow()) add(ready, Action.RECOVERY);
        if (!ready.isEmpty()) begin(ready.get(random.nextInt(ready.size())));
    }

    private void add(List<Action> ready, Action action) { if (isReady(action)) ready.add(action); }

    // ------------------------------------------------------------------ attacks

    private void perform(ServerLevel level, Action action, int tick, @Nullable LivingEntity target) {
        switch (action) {
            case SLASH -> {
                if (tick < action.warning) face(target, 20);
                if (tick == 1) playSound(SoundEvents.ARMOR_EQUIP_NETHERITE, 1.5f, 0.7f);
                if (tick == action.warning) slash(level);
            }
            case LANCE -> lance(level, tick, target);
            case PILLARS -> {
                face(target, 10);
                if (tick == 1 && target != null) pillars(level, target);
            }
            case SWEEP -> {
                if (tick == 1) {
                    level.addFreshEntity(SpellVisual.circle(level, position(), action.warning, (float) SWEEP_RADIUS * 2));
                    playSound(SoundEvents.PHANTOM_FLAP, 2, 0.5f);
                }
                if (tick == action.warning) sweep(level);
            }
            case BEAM -> beam(level, tick, target);
            case RECOVERY -> recover(level, tick);
            default -> {}
        }
    }

    private void face(@Nullable Entity target, float turn) {
        if (target == null) return;
        lookAt(target, turn, 40);
        yBodyRot = yHeadRot = getYRot();
    }

    private static float scaled(double damage) { return (float) (damage * AAConfig.ARCHANGEL_POWER.get()); }

    private List<LivingEntity> victims(AABB box) { return level().getEntitiesOfClass(LivingEntity.class, box, e -> !(e instanceof LightCreature) && e.isAlive() && !e.isSpectator()); }

    private boolean burn(LivingEntity target, double damage) { return target.hurt(Targeting.damage(Element.LIGHT, this, this), scaled(damage)); }

    private void slash(ServerLevel level) {
        swing(InteractionHand.MAIN_HAND);
        Vec3 facing = Vec3.directionFromRotation(0, getYRot());
        for (LivingEntity e : victims(getBoundingBox().inflate(SLASH_REACH))) {
            Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
            boolean inFront = to.lengthSqr() < 1 || to.normalize().dot(facing) > 0.5;
            if (inFront && to.length() <= SLASH_REACH + e.getBbWidth() / 2 && hasLineOfSight(e)) e.hurt(damageSources().mobAttack(this), scaled(getAttributeValue(Attributes.ATTACK_DAMAGE)));
        }
        for (int angle = -60; angle <= 60; angle += 10) {
            Vec3 p = position().add(Vec3.directionFromRotation(0, getYRot() + angle).scale(SLASH_REACH - 0.8)).add(0, 1.4, 0);
            level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0.05);
        }
        SpellFx.sound(level, position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
    }

    /** The direction is settled some ticks before it flies. */
    private void lance(ServerLevel level, int tick, @Nullable LivingEntity target) {
        Vec3 from = new Vec3(getX(), getY(0.7), getZ());
        if (tick == 1) playSound(SoundEvents.TRIDENT_RETURN, 2, 0.6f);
        if (tick <= LANCE_LOCK) {
            face(target, 30);
            if (target != null) aim = target.getBoundingBox().getCenter().subtract(from).normalize();
        }
        if (tick < Action.LANCE.warning) {
            Vec3 tip = from.add(aim.scale(1.5));
            level.sendParticles(ParticleTypes.END_ROD, tip.x, tip.y, tip.z, 3, 0.15, 0.15, 0.15, 0.01);
        }
        if (tick != Action.LANCE.warning || aim.lengthSqr() < 0.5) return;
        LightBolt bolt = new LightBolt(this, scaled(LANCE_DAMAGE), true);
        bolt.setPos(from);
        bolt.shoot(aim.x, aim.y, aim.z, 1.5f, 0);
        level.addFreshEntity(bolt);
        swing(InteractionHand.MAIN_HAND);
        playSound(SoundEvents.TRIDENT_THROW, 2, 0.8f);
    }

    /** One where the target stands and the others around it, never overlapping. */
    private void pillars(ServerLevel level, LivingEntity target) {
        int wanted = isUnbound() ? 5 : 3;
        List<Vec3> spots = new ArrayList<>();
        for (int attempt = 0; attempt < 40 && spots.size() < wanted; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2, r = attempt == 0 ? 0 : PILLAR_DISTANCE + random.nextDouble() * 4;
            double x = target.getX() + Math.cos(angle) * r, z = target.getZ() + Math.sin(angle) * r;
            var ground = Ground.find(level, x, target.getY(), z, 6);
            if (ground.isEmpty()) continue;
            Vec3 at = new Vec3(x, ground.getAsDouble(), z);
            if (spots.stream().noneMatch(s -> s.subtract(at).horizontalDistance() < PILLAR_DISTANCE)) spots.add(at);
        }
        int warning = Action.PILLARS.warning;
        for (Vec3 at : spots) {
            level.addFreshEntity(SpellVisual.circle(level, at, warning, (float) PILLAR_RADIUS * 2));
            SpellScheduler.schedule(warning, () -> { if (isAlive() && !isRemoved()) pillar(level, at); });
        }
        playSound(SoundEvents.BEACON_POWER_SELECT, 2.5f, 0.6f);
    }

    private void pillar(ServerLevel level, Vec3 at) {
        level.addFreshEntity(SpellVisual.pillar(level, at, 12, (float) PILLAR_RADIUS * 2));
        SpellFx.sound(level, at, SoundEvents.TRIDENT_THUNDER, 0.7f, 1.6f);
        for (LivingEntity e : victims(new AABB(at, at).inflate(PILLAR_RADIUS, 0, PILLAR_RADIUS).expandTowards(0, 8, 0))) {
            boolean inside = e.position().subtract(at).horizontalDistance() <= PILLAR_RADIUS;
            // A wall between its center and the target is cover.
            if (inside && isOpen(at.add(0, 1, 0), e.getEyePosition()) && burn(e, PILLAR_DAMAGE)) CorruptionEffect.add(e, this);
        }
    }

    private boolean isOpen(Vec3 from, Vec3 to) { return Targeting.clipBlocks(this, from, to).getType() == net.minecraft.world.phys.HitResult.Type.MISS; }

    private void sweep(ServerLevel level) {
        for (LivingEntity e : victims(getBoundingBox().inflate(SWEEP_RADIUS, 1, SWEEP_RADIUS))) {
            Vec3 away = e.position().subtract(position()).multiply(1, 0, 1);
            if (away.length() > SWEEP_RADIUS + e.getBbWidth() / 2 || !hasLineOfSight(e) || !e.hurt(damageSources().mobAttack(this), scaled(SWEEP_DAMAGE))) continue;
            double held = 1 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            Vec3 direction = away.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, getYRot()) : away.normalize();
            if (held > 0) Targeting.push(e, direction.scale(1.5 * held).add(0, 0.45 * held, 0));
        }
        for (double r = 1.5; r <= SWEEP_RADIUS; r += 0.7) SpellFx.ring(level, ParticleTypes.CLOUD, position().add(0, 0.8, 0), r, (int) (r * 7));
        SpellFx.sound(level, position(), SoundEvents.ENDER_DRAGON_FLAP, 1.5f, 1);
    }

    private void beam(ServerLevel level, int tick, @Nullable LivingEntity target) {
        Vec3 from = new Vec3(getX(), getY(0.72), getZ());
        int warning = Action.BEAM.warning;
        Vec3 wanted = target == null ? aim : target.getBoundingBox().getCenter().subtract(from).normalize();
        if (tick == 1) {
            aim = wanted;
            playSound(SoundEvents.BEACON_ACTIVATE, 2.5f, 1.6f);
        }
        aim = turn(aim, wanted, tick <= warning ? 8 : BEAM_TURN);
        if (aim.lengthSqr() < 0.5) return;
        setYRot((float) (Mth.atan2(aim.z, aim.x) * Mth.RAD_TO_DEG) - 90);
        yBodyRot = yHeadRot = getYRot();
        setXRot((float) (-Mth.atan2(aim.y, aim.horizontalDistance()) * Mth.RAD_TO_DEG));
        Vec3 end = Targeting.clipBlocks(this, from, from.add(aim.scale(BEAM_RANGE))).getLocation();
        if (tick <= warning) {
            if (tick % 3 == 0) SpellFx.line(level, ParticleTypes.END_ROD, from, end, 1.5);
            return;
        }
        if (tick % 2 == 0) SpellFx.line(level, ModParticles.BEAM.get(), from, end, 0.2);
        if (tick % 10 == 1) playSound(SoundEvents.BEACON_AMBIENT, 3, 1.8f);
        if ((tick - warning) % BEAM_PULSE == 0) {
            for (LivingEntity e : Targeting.alongLine(level, from, end, 0.5, e -> !(e instanceof LightCreature) && e.isAlive() && !e.isSpectator())) burn(e, BEAM_DAMAGE);
        }
    }

    /** Turns a direction towards another by some degrees at most. */
    private static Vec3 turn(Vec3 from, Vec3 to, float degrees) {
        double angle = Math.toDegrees(Math.acos(Mth.clamp(from.dot(to), -1, 1)));
        if (angle <= degrees) return to;
        Vec3 mixed = from.lerp(to, degrees / angle);
        return mixed.lengthSqr() < 1.0E-3 ? from : mixed.normalize();
    }

    /** What hurts it meanwhile is taken from the healing; see {@link #hurt}. */
    private void recover(ServerLevel level, int tick) {
        if (tick == 1) playSound(SoundEvents.BEACON_POWER_SELECT, 2, 1.4f);
        if (tick % 5 == 0) SpellFx.ring(level, ParticleTypes.END_ROD, position().add(0, 0.2 + tick / 25.0, 0), 1.6, 16);
        if (tick % 10 != 0 || recovery <= 0) return;
        float part = recovery / ((Action.RECOVERY.length - tick) / 10 + 1);
        recovery -= part;
        heal(part);
        SpellFx.around(level, ParticleTypes.HEART, this, 2, 0);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (hasBarrier() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) amount *= 1 - BARRIER_REDUCTION;
        float before = getHealth();
        boolean hurt = super.hurt(source, amount);
        if (action() == Action.RECOVERY) recovery = Math.max(0, recovery - Math.max(0, before - getHealth()));
        return hurt;
    }

    private void unbind(ServerLevel level) {
        entityData.set(UNBOUND, true);
        nameBar();
        level.sendParticles(ParticleTypes.FLASH, getX(), getY(0.6), getZ(), 2, 0.3, 0.3, 0.3, 0);
        for (int i = 1; i <= 4; i++) SpellFx.ring(level, ParticleTypes.END_ROD, position().add(0, i * 0.7, 0), i, i * 14);
        SpellFx.sound(level, position(), SoundEvents.ENDER_DRAGON_GROWL, 1.5f, 1.4f);
    }

    // ------------------------------------------------------------------ movement

    /** Counts up from a negative number on the ground, and down to zero in the air. */
    private void fly(@Nullable LivingEntity target) {
        if (!isFlyingLow()) {
            if (target == null) return;
            // Out of its reach on foot: it does not wait below.
            unreachable = getNavigation().isDone() && distanceTo(target) > SLASH_REACH + 1 && action() == Action.NONE ? unreachable + 1 : 0;
            if (++flightTicks < 0 && unreachable < 80 || action() != Action.NONE) return;
            unreachable = stuck = 0;
            flightTicks = 90 + random.nextInt(50);
            entityData.set(FLYING, true);
            setNoGravity(true);
            getNavigation().stop();
            playSound(SoundEvents.PHANTOM_FLAP, 2, 0.7f);
            return;
        }
        if (action() == Action.NONE) flightTicks--;
        if (flightTicks <= 0 || target == null || stuck > 30) {
            land();
            return;
        }
        // Low, and never far: within reach of a bow, and of a jump when it passes over.
        Vec3 away = position().subtract(target.position()).multiply(1, 0, 1);
        double distance = away.length();
        Vec3 side = distance < 0.1 ? new Vec3(1, 0, 0) : away.normalize();
        Vec3 goal = target.position().add(side.yRot(0.35f).scale(7)).add(0, HOVER, 0);
        Vec3 way = goal.subtract(position());
        double speed = action() == Action.NONE ? 0.32 : 0.04;
        Vec3 motion = way.length() < 0.5 ? Vec3.ZERO : way.normalize().scale(Math.min(speed, way.length() * 0.2));
        setDeltaMovement(getDeltaMovement().scale(0.7).add(motion.scale(0.3)));
        stuck = horizontalCollision || verticalCollision && !onGround() ? stuck + 1 : Math.max(0, stuck - 1);
        if (action() == Action.NONE) face(target, 15);
    }

    private void land() {
        entityData.set(FLYING, false);
        setNoGravity(false);
        flightTicks = -(220 + random.nextInt(100));
    }

    /** Follows its target on foot whenever it is doing nothing else. The blows are given by the actions. */
    private final class ChaseGoal extends MeleeAttackGoal {
        ChaseGoal() { super(FallenArchangel.this, 1, true); }

        @Override public boolean canUse() { return isFree() && super.canUse(); }
        @Override public boolean canContinueToUse() { return isFree() && super.canContinueToUse(); }
        @Override protected void checkAndPerformAttack(LivingEntity target, double distanceSqr) {}
        private boolean isFree() { return action() == Action.NONE && !isFlyingLow(); }
    }

    // ------------------------------------------------------------------ boss

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel level) {
            updateBar(level);
            if (isFlyingLow() && tickCount % 14 == 0) playSound(SoundEvents.PHANTOM_FLAP, 1, 0.8f);
            return;
        }
        wingsBefore = wings;
        raisedBefore = raised;
        Action action = action();
        wings += ((isFlyingLow() || action == Action.SWEEP || action == Action.RECOVERY ? 1 : isUnbound() ? 0.6f : 0.15f) - wings) * 0.2f;
        raised = Mth.clamp(raised + (action == Action.NONE ? -0.2f : 0.15f), 0, 1);
        if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.END_ROD, getRandomX(1), getRandomY(), getRandomZ(1), 0, 0.01, 0);
        if (hasBarrier()) for (int i = 0; i < 4; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            level().addParticle(ParticleTypes.WAX_ON, getX() + Math.cos(angle) * 1.4, getRandomY(), getZ() + Math.sin(angle) * 1.4, 0, 0, 0);
        }
    }

    /** 0: folded, 1: spread. */
    public float wings(float partialTick) { return Mth.lerp(partialTick, wingsBefore, wings); }
    public float raisedArms(float partialTick) { return Mth.lerp(partialTick, raisedBefore, raised); }

    private void updateBar(ServerLevel level) {
        for (ServerPlayer player : List.copyOf(bar.getPlayers())) if (player.isRemoved() || !isNear(player)) bar.removePlayer(player);
        for (ServerPlayer player : level.players()) if (isNear(player)) bar.addPlayer(player);
        bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
    }

    private boolean isNear(ServerPlayer player) { return player.level() == level() && player.closerThan(this, getTarget() == player ? FIGHT_RANGE : BAR_RANGE); }

    private void nameBar() {
        bar.setName(isUnbound() ? Component.translatable("entity.ancientarcana.fallen_archangel.unbound", getDisplayName()) : getDisplayName());
        bar.setColor(isUnbound() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.YELLOW);
    }

    /** For the tests. */
    public Component barName() { return bar.getName(); }

    /** Corruption is its own; it cannot be turned against its recovery. */
    @Override public boolean canBeAffected(MobEffectInstance effect) { return effect.getEffect() != ModEffects.CORRUPTION.get() && super.canBeAffected(effect); }

    @Override
    public void remove(RemovalReason reason) {
        // An unloaded boss is alive; one that was killed or erased is not.
        if (reason.shouldDestroy()) release();
        bar.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead) release();
    }

    private void release() {
        if (sanctuary != null && level() instanceof ServerLevel level) SanctuaryData.get(level).bossGone(level, sanctuary, getUUID());
    }

    @Override
    protected void tickDeath() {
        super.tickDeath();
        if (level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.END_ROD, getX(), getY(0.5), getZ(), 12, 0.5, 1, 0.5, 0.15);
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override protected boolean canRide(Entity vehicle) { return false; }
    @Override protected SoundEvent getAmbientSound() { return bar.getPlayers().isEmpty() ? null : SoundEvents.EVOKER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.IRON_GOLEM_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.WITHER_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.7f; }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        nameBar();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Unbound", isUnbound());
        tag.putIntArray("Cooldowns", cooldowns);
        if (sanctuary != null) tag.put("Sanctuary", NbtUtils.writeBlockPos(sanctuary));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(UNBOUND, tag.getBoolean("Unbound"));
        int[] saved = tag.getIntArray("Cooldowns");
        System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        if (tag.contains("Sanctuary")) sanctuary = NbtUtils.readBlockPos(tag.getCompound("Sanctuary"));
        // Whatever it was doing in the air ends when it is loaded.
        setNoGravity(false);
        nameBar();
    }
}
