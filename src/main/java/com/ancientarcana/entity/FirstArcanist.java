package com.ancientarcana.entity;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.Ground;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.SupremeArts;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.CitadelBlocks;
import com.ancientarcana.registry.ModAdvancements;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.Element;
import com.ancientarcana.worldgen.CitadelData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * Master of the Arcane Citadel and last boss. It has two reserves of life, and what a blow has left after the first goes on to the second:
 * there is no moment in which it cannot be hurt, by anything. It does one thing at a time, always announced. It waits before its throne
 * until somebody comes or touches it, and follows wherever it is led.
 */
public final class FirstArcanist extends Monster implements ArcaneCreature {
    /**
     * Order of the ordinals is saved.
     *
     * cooldown: least ticks between the end of one and the next; length: ticks it is busy; warning: ticks before the first blow;
     * hastened: whether the second phase shortens the cooldown.
     */
    public enum Action {
        NONE(0, 0, 0, false), SLASH(22, 14, 8, true), CLEAVE(160, 40, 16, true), RUPTURE(220, 44, 24, true), EARTHBREAKER(260, 38, 24, true), VERDICT(240, 38, 26, true), GRASP(280, 72, 60, true),
        PURSUIT(220, 34, 14, true), DRAIN(440, 80, 20, false), BARRIER(560, 14, 10, false), RAISE(500, 40, 30, true), ANNIHILATION(600, 70, 40, true),
        FROZEN(280, 36, 16, false), STORM(400, 80, 18, false), JUDGEMENT(1500, 160, 100, false);

        final int cooldown, length, warning;
        final boolean hastened;

        Action(int cooldown, int length, int warning, boolean hastened) {
            this.cooldown = cooldown;
            this.length = length;
            this.warning = warning;
            this.hastened = hastened;
        }

        public int warning() { return warning; }
        public int cooldown() { return cooldown; }
        boolean isSupreme() { return this == ANNIHILATION || this == JUDGEMENT; }
        /** Those that fall on a marked place, whatever is between it and the boss. */
        boolean isPlaced() { return this == RUPTURE || this == VERDICT || this == STORM; }
    }

    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(FirstArcanist.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BARRIER = SynchedEntityData.defineId(FirstArcanist.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> UNBOUND = SynchedEntityData.defineId(FirstArcanist.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> AWAKE = SynchedEntityData.defineId(FirstArcanist.class, EntityDataSerializers.BOOLEAN);

    public static final int MAX_SERVANTS = 8;
    /** Damage of the two supreme arts, the same as in the hands of a player whatever the config says about those. */
    public static final double ANNIHILATION_DAMAGE = 300, JUDGEMENT_DAMAGE = 999;
    private static final double SLASH_REACH = 4.5, CLEAVE_REACH = 6.5, CLEAVE_DAMAGE = 32, RUPTURE_RADIUS = 3, RUPTURE_DAMAGE = 38, QUAKE_RADIUS = 14, QUAKE_DAMAGE = 45, PILLAR_RADIUS = 2.5, PILLAR_DAMAGE = 42,
            GRASP_RADIUS = 7, GRASP_DAMAGE = 40, PULL = 0.17, DASH = 12, DASH_SPEED = 1.3, PURSUIT_DAMAGE = 36, DRAIN_RANGE = 12, DRAIN_DAMAGE = 8, TRAIL_DAMAGE = 12, TRAIL_RADIUS = 1.5, STORM_RADIUS = 2.5, STORM_DAMAGE = 30;
    private static final int CUT_PAUSE = 14, RUPTURE_PAUSE = 6, GRASP_WARNING = 20, DRAIN_PULSE = 10, DRAIN_PULSES = 6, BARRIER_TICKS = 100, TRAIL_TICKS = 80, STORM_PAUSE = 10, STORMS = 6, LOCK = 13, UNBOUND_ANNIHILATION = 36, RECOVERY = 30,
            GAP = 26, REACTION = 10, EXCLUSION = 240, PATIENCE = 60;
    private static final float BARRIER_REDUCTION = 0.35f, BARRIER_STRENGTH = 160, DRAIN_HEALING = 0.5f, MAX_DRAIN_HEALING = 24, DRAIN_BREAK = 0.03f;
    private static final double HASTE = 0.85;
    private static final int BAR_RANGE = 48, FIGHT_RANGE = 96;
    private static final Element[] RUPTURES = {Element.FIRE, Element.ICE, Element.LIGHTNING};

    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    private final int[] cooldowns = new int[Action.values().length];
    private int actionTicks, gap = 30, barrierTicks, unseen;
    /** Whether the cooldown of the current action already runs. */
    private boolean released, chained;
    /** What the barrier can still stop. */
    private float barrierLeft;
    private float drained, wounded;
    private Vec3 mark = Vec3.ZERO;
    private float aimYaw, aimPitch;
    private List<Vec3> marks = new ArrayList<>();
    /** Those already reached by the current action, for attacks whose parts count as one. */
    private final Set<UUID> struck = new HashSet<>();
    private SpellVisual[] visuals = {};
    private final Lunge lunge = new Lunge();
    /** Places with ice and shadow on them, and when each one melts. */
    private final Map<Vec3, Long> trail = new LinkedHashMap<>();
    private final Map<UUID, Long> chilled = new HashMap<>();
    /** Servants not known to be dead, and when each one is gone anyway. Those in unloaded chunks count. */
    private final Map<UUID, Long> servants = new HashMap<>();
    /** Citadel whose throne waits for its death; null for those summoned elsewhere. */
    @Nullable private BlockPos citadel;
    // Client
    private float raised, raisedBefore;
    private int shownAction, shownTicks, unboundTicks;

    public FirstArcanist(EntityType<? extends FirstArcanist> type, Level level) {
        super(type, level);
        setMaxUpStep(1);
        xpReward = 500;
        cooldowns[Action.ANNIHILATION.ordinal()] = 240;
        cooldowns[Action.RAISE.ordinal()] = 200;
        cooldowns[Action.DRAIN.ordinal()] = 240;
        cooldowns[Action.BARRIER.ordinal()] = 160;
        cooldowns[Action.EARTHBREAKER.ordinal()] = 80;
        setPersistenceRequired();
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.GODSLAYER.get()));
        setDropChance(EquipmentSlot.MAINHAND, 0);
        setCanPickUpLoot(false);
        AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null && !level.isClientSide) health.setBaseValue(AAConfig.ARCANIST_RESERVE.get());
        setHealth(getMaxHealth());
    }

    /** Most of its strength is that of the sword it holds, as with anybody else: 50 in all. */
    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 1000).add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.ARMOR, 24).add(Attributes.ARMOR_TOUGHNESS, 12)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.KNOCKBACK_RESISTANCE, 0.45).add(Attributes.FOLLOW_RANGE, 56);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION, 0);
        entityData.define(BARRIER, false);
        entityData.define(UNBOUND, false);
        entityData.define(AWAKE, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new ChaseGoal());
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, ArcaneCreature.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public void setCitadel(BlockPos origin) { citadel = origin.immutable(); }
    public Action action() { return Action.values()[Math.floorMod(entityData.get(ACTION), Action.values().length)]; }
    public boolean hasBarrier() { return entityData.get(BARRIER); }
    /** Second phase; it never goes back. */
    public boolean isUnbound() { return entityData.get(UNBOUND); }
    /** Whether the fight has begun. Only its patience depends on it: asleep it can be hurt all the same. */
    public boolean isAwake() { return entityData.get(AWAKE); }

    // ------------------------------------------------------------------ the two reserves

    /**
     * Everything that hurts it ends here, after the armor, the resistances and the events of other mods, so this is where one reserve gives
     * way to the next. A great enough blow goes through both.
     */
    @Override
    public void setHealth(float health) {
        if (level() instanceof ServerLevel level && isAlive()) {
            if (health < getHealth() && action() == Action.DRAIN) wounded += getHealth() - health;
            if (health <= 0 && !isUnbound()) {
                unbind(level);
                health = getMaxHealth() + health;
            }
        }
        super.setHealth(health);
    }

    private void unbind(ServerLevel level) {
        entityData.set(UNBOUND, true);
        nameBar();
        cooldowns[Action.JUDGEMENT.ordinal()] = EXCLUSION;
        cooldowns[Action.FROZEN.ordinal()] = cooldowns[Action.STORM.ordinal()] = 60;
        ParticleOptions[] schools = {ParticleTypes.FLAME, ParticleTypes.END_ROD, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.WITCH};
        for (int i = 0; i < 6; i++) SpellFx.ring(level, schools[i % schools.length], position().add(0, 0.3 + i * 0.6, 0), 1 + i, (i + 1) * 14);
        SpellFx.around(level, ParticleTypes.END_ROD, this, 80, 0.2);
        level.addFreshEntity(SpellVisual.arcane(level, position(), 40, 12, 0xE6F4FF));
        SpellFx.sound(level, position(), SoundEvents.WITHER_SPAWN, 2, 1.4f);
        SpellFx.sound(level, position(), SoundEvents.BEACON_ACTIVATE, 3, 0.6f);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && amount > 0 && !isInvulnerableTo(source)) wake();
        boolean covered = hasBarrier() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        boolean hurt = super.hurt(source, covered ? amount * (1 - BARRIER_REDUCTION) : amount);
        if (hurt && covered && !level().isClientSide && (barrierLeft -= amount * BARRIER_REDUCTION) <= 0) endBarrier();
        return hurt;
    }

    private void wake() {
        if (isAwake()) return;
        entityData.set(AWAKE, true);
        gap = 30;
        playSound(SoundEvents.WARDEN_EMERGE, 3, 1.4f);
    }

    // ------------------------------------------------------------------ choosing

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        for (int i = 0; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (gap > 0) gap--;
        if (barrierTicks > 0 && --barrierTicks == 0) endBarrier();
        count(level);
        freeze(level);
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || target.level() != level())) setTarget(target = null);
        if (target != null) wake();
        if (action() != Action.NONE) {
            perform(level, action(), ++actionTicks, target);
            if (action() != Action.NONE && actionTicks >= length(action())) finish();
        } else if (target != null) choose(target);
    }

    private int length(Action action) {
        if (action == Action.CLEAVE && isUnbound()) return action.length + CUT_PAUSE;
        if (action == Action.SLASH && chained) return action.length + CUT_PAUSE;
        if (action == Action.ANNIHILATION) return warning(action) + RECOVERY;
        return action.length;
    }

    public int warning(Action action) { return action == Action.ANNIHILATION && isUnbound() ? UNBOUND_ANNIHILATION : action.warning; }
    private boolean isReady(Action action) { return cooldowns[action.ordinal()] <= 0; }

    /** Forces an attack, for the tests. */
    public void begin(Action action) {
        actionTicks = 0;
        released = chained = false;
        struck.clear();
        marks = new ArrayList<>();
        visuals = new SpellVisual[0];
        entityData.set(ACTION, action.ordinal());
        getNavigation().stop();
    }

    /** Chooses nothing for a while, for the tests. */
    public void pause() {
        gap = 20;
        cooldowns[Action.SLASH.ordinal()] = Math.max(20, cooldowns[Action.SLASH.ordinal()]);
    }

    /** For the tests. */
    public int cooldown(Action action) { return cooldowns[action.ordinal()]; }

    /** The attack is out, or was given up: from here it begins to be ready again, although the boss may still be recovering from it. */
    private void release() {
        if (released) return;
        released = true;
        Action done = action();
        int cooldown = isUnbound() && done.hastened ? (int) Math.round(done.cooldown * HASTE) : done.cooldown;
        cooldowns[done.ordinal()] = cooldown;
        Action other = done == Action.ANNIHILATION ? Action.JUDGEMENT : done == Action.JUDGEMENT ? Action.ANNIHILATION : null;
        if (other != null) cooldowns[other.ordinal()] = Math.max(EXCLUSION, cooldowns[other.ordinal()]);
    }

    private void finish() {
        release();
        Action done = action();
        for (SpellVisual visual : visuals) visual.discard();
        if (lunge.isActive()) lunge.stop(this);
        entityData.set(ACTION, 0);
        actionTicks = 0;
        if (done != Action.SLASH) gap = done == Action.BARRIER || done == Action.PURSUIT ? REACTION : isUnbound() ? GAP * 3 / 4 : GAP;
    }

    private void choose(LivingEntity target) {
        double distance = distanceTo(target);
        boolean visible = hasLineOfSight(target);
        unseen = visible ? 0 : unseen + 1;
        if (visible && distance <= SLASH_REACH + target.getBbWidth() / 2 && isReady(Action.SLASH) && (gap > 0 || random.nextInt(3) != 0)) {
            begin(Action.SLASH);
            return;
        }
        if (gap > 0 || !visible && unseen < PATIENCE) return;
        List<Action> ready = new ArrayList<>();
        for (Action action : Action.values()) {
            if (!isReady(action) || !visible && !action.isPlaced() || !suits(action, target, distance)) continue;
            // The supreme arts are not left for later.
            for (int i = action.isSupreme() ? 3 : 1; i > 0; i--) ready.add(action);
        }
        if (!ready.isEmpty()) begin(ready.get(random.nextInt(ready.size())));
    }

    private boolean suits(Action action, LivingEntity target, double distance) {
        return switch (action) {
            case CLEAVE -> distance < CLEAVE_REACH;
            case RUPTURE, VERDICT -> distance < 32;
            case EARTHBREAKER -> distance < QUAKE_RADIUS - 2 && target.onGround();
            case GRASP -> distance < 22;
            case PURSUIT -> distance > 5 && distance < 18;
            case DRAIN -> distance < DRAIN_RANGE - 2;
            case BARRIER -> hurtTime > 0 && !hasBarrier();
            case RAISE -> servants.size() <= MAX_SERVANTS - 2;
            case ANNIHILATION -> distance > 4 && distance < SupremeArts.ANNIHILATION_RANGE - 6;
            case FROZEN -> isUnbound() && distance > 3 && distance < 16;
            case STORM -> isUnbound() && distance < 32;
            case JUDGEMENT -> isUnbound() && distance < SupremeArts.JUDGEMENT_RADIUS - 6;
            default -> false;
        };
    }

    // ------------------------------------------------------------------ attacks

    private void perform(ServerLevel level, Action action, int tick, @Nullable LivingEntity target) {
        switch (action) {
            case SLASH -> slash(level, tick, target);
            case CLEAVE -> cleave(level, tick, target);
            case RUPTURE -> rupture(level, tick, target);
            case EARTHBREAKER -> quake(level, tick, target);
            case VERDICT -> verdict(level, tick, target);
            case GRASP -> grasp(level, tick, target);
            case PURSUIT, FROZEN -> dash(level, action, tick, target);
            case DRAIN -> drain(level, tick, target);
            case BARRIER -> {
                if (tick == 1) playSound(SoundEvents.BEACON_POWER_SELECT, 2, 0.6f);
                if (tick == action.warning) {
                    barrierTicks = BARRIER_TICKS;
                    barrierLeft = BARRIER_STRENGTH;
                    entityData.set(BARRIER, true);
                    playSound(SoundEvents.BEACON_ACTIVATE, 2, 1.5f);
                }
            }
            case RAISE -> raise(level, tick, target);
            case ANNIHILATION -> annihilation(level, tick, target);
            case STORM -> storm(level, tick, target);
            case JUDGEMENT -> judgement(level, tick);
            default -> {}
        }
    }

    private void face(@Nullable Entity target, float turn) {
        if (target == null) return;
        lookAt(target, turn, 40);
        yBodyRot = yHeadRot = getYRot();
    }

    private static float scaled(double damage) { return (float) (damage * AAConfig.ARCANIST_POWER.get()); }
    private boolean strike(LivingEntity target, Element element, double damage) { return target.hurt(Targeting.damage(element, this, this), scaled(damage)); }

    /** Those on a circle of ground that no wall hides from its center. */
    private List<LivingEntity> victims(Vec3 center, double radius, double height) {
        return level().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius, 1, radius).expandTowards(0, height, 0), e -> ArcaneCreature.isOutsider(e)
                && e.position().subtract(center).horizontalDistance() <= radius && Targeting.clipBlocks(this, center.add(0, 1, 0), e.getEyePosition()).getType() == HitResult.Type.MISS);
    }

    private List<LivingEntity> inFront(double reach, double halfAngle) {
        Vec3 facing = Vec3.directionFromRotation(0, getYRot());
        double least = Math.cos(Math.toRadians(halfAngle));
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 1, reach), e -> {
            Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
            return ArcaneCreature.isOutsider(e) && to.length() <= reach + e.getBbWidth() / 2 && (to.lengthSqr() < 1 || to.normalize().dot(facing) >= least) && hasLineOfSight(e);
        });
    }

    private Vec3 ground(Vec3 at) { return new Vec3(at.x, Ground.find(level(), at.x, at.y, at.z, 8).orElse(at.y), at.z); }

    /** Two of the common blows only when the first leaves the target at hand. */
    private void slash(ServerLevel level, int tick, @Nullable LivingEntity target) {
        int warning = Action.SLASH.warning, blow = tick <= Action.SLASH.length && !chained ? tick : tick - CUT_PAUSE;
        if (blow < warning - 2 && blow > 0) face(target, 25);
        if (blow == 1) playSound(SoundEvents.ARMOR_EQUIP_NETHERITE, 1.5f, 0.6f);
        if (tick != warning && !(chained && tick == warning + CUT_PAUSE)) return;
        if (tick == warning) chained = isUnbound() && target != null && distanceTo(target) < SLASH_REACH + 1.5 && random.nextInt(5) < 3;
        swing(InteractionHand.MAIN_HAND);
        for (LivingEntity e : inFront(SLASH_REACH, 60)) e.hurt(damageSources().mobAttack(this), scaled(getAttributeValue(Attributes.ATTACK_DAMAGE)));
        Vec3 facing = Vec3.directionFromRotation(0, getYRot());
        for (int i = -4; i <= 4; i++) {
            Vec3 p = position().add(0, 1.4 + (tick == warning ? i : -i) * 0.12, 0).add(facing.yRot(i * 0.24f).scale(SLASH_REACH - 0.8));
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        SpellFx.sound(level, position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.6f, 0.5f);
    }

    /** It turns between one cut and the next, never during the last moments of any. */
    private void cleave(ServerLevel level, int tick, @Nullable LivingEntity target) {
        int warning = Action.CLEAVE.warning, cuts = isUnbound() ? 3 : 2, next = tick <= warning ? warning : warning + (tick - warning + CUT_PAUSE - 1) / CUT_PAUSE * CUT_PAUSE;
        boolean more = (next - warning) / CUT_PAUSE < cuts;
        if (!more) return;
        if (next - tick > 6) face(target, 20);
        Vec3 facing = Vec3.directionFromRotation(0, getYRot());
        if (tick == 1) playSound(SoundEvents.TRIDENT_THUNDER, 1, 1.8f);
        if (next - tick <= 6 && next != tick) for (int i = -6; i <= 6; i += 2) {
            Vec3 p = position().add(0, 0.2, 0).add(facing.yRot(i * 0.18f).scale(CLEAVE_REACH * (next - tick) / 6.0));
            level.sendParticles(ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        if (tick != next) return;
        swing(InteractionHand.MAIN_HAND, true);
        for (LivingEntity e : inFront(CLEAVE_REACH, 65)) strike(e, Element.ARCANE, CLEAVE_DAMAGE);
        for (int i = -7; i <= 7; i++) for (double r = 2.5; r <= CLEAVE_REACH; r += 2) {
            Vec3 p = position().add(0, 1.2, 0).add(facing.yRot(i * 0.16f).scale(r));
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0, 0, 0, 0.02);
        }
        SpellFx.sound(level, position(), SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.4f);
        SpellFx.sound(level, position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 0.8f);
        if ((next - warning) / CUT_PAUSE == cuts - 1) release();
    }

    /** Places around the target, that one first, none too near another. */
    private void place(@Nullable LivingEntity target, int count, double spread, double spacing) {
        Vec3 center = target == null ? position() : target.position();
        marks.add(ground(center));
        for (int attempt = 0; attempt < 60 && marks.size() < count; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2, r = spacing + random.nextDouble() * (spread - spacing);
            Vec3 at = ground(center.add(Math.cos(angle) * r, 0, Math.sin(angle) * r));
            if (marks.stream().allMatch(m -> m.subtract(at).horizontalDistance() >= spacing)) marks.add(at);
        }
    }

    private void rupture(ServerLevel level, int tick, @Nullable LivingEntity target) {
        face(target, 10);
        if (tick == 1) {
            place(target, RUPTURES.length, 11, RUPTURE_RADIUS * 2);
            playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 2, 0.6f);
        }
        for (int i = 0; i < marks.size(); i++) {
            int age = tick - i * RUPTURE_PAUSE;
            Element element = RUPTURES[i];
            Vec3 at = marks.get(i);
            if (age == 1) level.addFreshEntity(SpellVisual.arcane(level, at, Action.RUPTURE.warning, (float) RUPTURE_RADIUS * 2, ArcaneBolt.color(element)));
            if (age != Action.RUPTURE.warning) continue;
            for (LivingEntity e : victims(at, RUPTURE_RADIUS, 4)) strike(e, element, RUPTURE_DAMAGE);
            level.sendParticles(ArcaneBolt.particle(element), at.x, at.y + 1, at.z, 90, 1.3, 0.9, 1.3, 0.1);
            if (element == Element.LIGHTNING) SpellFx.arc(level, ParticleTypes.ELECTRIC_SPARK, at.add(0, 12, 0), at);
            SpellFx.sound(level, at, element == Element.FIRE ? SoundEvents.GENERIC_EXPLODE : element == Element.ICE ? SoundEvents.GLASS_BREAK : SoundEvents.LIGHTNING_BOLT_IMPACT, 1.5f, 0.8f);
            if (i == marks.size() - 1) release();
        }
    }

    private void quake(ServerLevel level, int tick, @Nullable LivingEntity target) {
        int warning = Action.EARTHBREAKER.warning;
        if (tick == 1) {
            mark = ground(position());
            level.addFreshEntity(SpellVisual.arcane(level, mark, warning, (float) QUAKE_RADIUS * 2, ArcaneBolt.color(Element.EARTH)));
            playSound(SoundEvents.RAVAGER_ROAR, 2, 0.4f);
        }
        if (tick != warning) return;
        for (LivingEntity e : victims(mark, QUAKE_RADIUS, 2)) if (e.onGround() && strike(e, Element.EARTH, QUAKE_DAMAGE)) ArcaneColossus.throwBack(this, e, 1.4);
        var rubble = new BlockParticleOption(ParticleTypes.BLOCK, CitadelBlocks.CITADEL_BRICKS.get().defaultBlockState());
        for (double r = 2; r <= QUAKE_RADIUS; r += 2) SpellFx.ring(level, rubble, mark.add(0, 0.2, 0), r, (int) (r * 8));
        SpellFx.sound(level, mark, SoundEvents.GENERIC_EXPLODE, 2, 0.5f);
        SpellFx.sound(level, mark, SoundEvents.ANVIL_LAND, 1.5f, 0.4f);
        release();
    }

    private void verdict(ServerLevel level, int tick, @Nullable LivingEntity target) {
        int warning = Action.VERDICT.warning;
        face(target, 10);
        if (tick == 1) {
            place(target, isUnbound() ? 6 : 4, 9, 4.2);
            for (Vec3 at : marks) level.addFreshEntity(SpellVisual.arcane(level, at, warning, (float) PILLAR_RADIUS * 2, ArcaneBolt.color(Element.LIGHT)));
            playSound(SoundEvents.BELL_RESONATE, 2, 1.2f);
        }
        if (tick != warning) return;
        for (Vec3 at : marks) {
            level.addFreshEntity(SpellVisual.pillar(level, at, 12, (float) PILLAR_RADIUS * 2));
            for (LivingEntity e : victims(at, PILLAR_RADIUS, 12)) if (struck.add(e.getUUID())) strike(e, Element.LIGHT, PILLAR_DAMAGE);
            SpellFx.sound(level, at, SoundEvents.BEACON_DEACTIVATE, 1.5f, 1.6f);
        }
        release();
    }

    private void grasp(ServerLevel level, int tick, @Nullable LivingEntity target) {
        int burst = Action.GRASP.warning;
        face(target, 10);
        if (tick == 1) {
            mark = ground(target == null ? position() : target.position());
            level.addFreshEntity(SpellVisual.arcane(level, mark, burst, (float) GRASP_RADIUS * 2, ArcaneBolt.color(Element.DARKNESS)));
            SpellFx.sound(level, mark, SoundEvents.SOUL_ESCAPE, 3, 0.4f);
        }
        if (tick > GRASP_WARNING && tick < burst) {
            if (tick % 2 == 0) SpellFx.ring(level, ParticleTypes.SOUL_FIRE_FLAME, mark.add(0, 0.3, 0), GRASP_RADIUS * (1 - (tick - GRASP_WARNING) % 20 / 20.0), 16);
            if (tick % 6 == 0) for (LivingEntity e : victims(mark, GRASP_RADIUS, 4)) pull(e);
            if (tick % 20 == 0) SpellFx.sound(level, mark, SoundEvents.WARDEN_HEARTBEAT, 2, 0.7f);
        }
        if (tick != burst) return;
        level.addFreshEntity(SpellVisual.hands(level, mark, 14, (float) GRASP_RADIUS * 2));
        for (LivingEntity e : victims(mark, GRASP_RADIUS, 4)) if (strike(e, Element.DARKNESS, GRASP_DAMAGE)) e.addEffect(ConvergenceMage.curse(100), this);
        SpellFx.sound(level, mark, SoundEvents.GENERIC_EXPLODE, 2, 0.5f);
        release();
    }

    /** Slower than anybody walks away. */
    private void pull(LivingEntity target) {
        Vec3 to = mark.subtract(target.position()).multiply(1, 0, 1);
        double strength = PULL * (1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (to.length() < 0.8 || strength <= 0) return;
        Vec3 motion = to.normalize().scale(strength);
        target.setDeltaMovement(motion.x, target.getDeltaMovement().y, motion.z);
        target.hurtMarked = true;
    }

    /** Dark Pursuit wounds what it runs into; Frozen Shadows only by what it leaves behind. */
    private void dash(ServerLevel level, Action action, int tick, @Nullable LivingEntity target) {
        boolean frozen = action == Action.FROZEN;
        if (tick < action.warning) {
            if (action.warning - tick > 5) face(target, 25);
            SpellFx.around(level, frozen ? ParticleTypes.SNOWFLAKE : ParticleTypes.LARGE_SMOKE, this, 5, 0.03);
            if (tick == 1) playSound(frozen ? SoundEvents.PLAYER_HURT_FREEZE : SoundEvents.PHANTOM_SWOOP, 2, 0.5f);
            return;
        }
        if (tick == action.warning) {
            lunge.begin(this, Vec3.directionFromRotation(0, getYRot()), DASH, DASH_SPEED);
            playSound(SoundEvents.ENDERMAN_TELEPORT, 2, 0.5f);
            release();
        }
        if (!lunge.isActive()) return;
        if (frozen) leaveFrost(level);
        else SpellFx.around(level, ParticleTypes.SOUL_FIRE_FLAME, this, 8, 0.02);
        for (LivingEntity e : lunge.tick(this, 0.5, ArcaneCreature::isOutsider)) if (!frozen && struck.add(e.getUUID())) strike(e, Element.DARKNESS, PURSUIT_DAMAGE);
    }

    private void leaveFrost(ServerLevel level) {
        Vec3 at = ground(position());
        if (trail.keySet().stream().anyMatch(p -> p.distanceTo(at) < 1.2)) return;
        trail.put(at, level.getGameTime() + TRAIL_TICKS);
        level.addFreshEntity(SpellVisual.arcane(level, at, TRAIL_TICKS, (float) TRAIL_RADIUS * 2, ArcaneBolt.color(Element.ICE)));
    }

    /** Whoever stays on the trail is hurt once each second, however many parts of it are under them. */
    private void freeze(ServerLevel level) {
        if (trail.isEmpty()) return;
        long now = level.getGameTime();
        trail.values().removeIf(until -> until <= now);
        for (Vec3 at : trail.keySet()) {
            if ((now + (long) at.x) % 4 == 0) level.sendParticles((now & 4) == 0 ? ParticleTypes.SNOWFLAKE : ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.2, at.z, 2, 0.7, 0.1, 0.7, 0.01);
            for (LivingEntity e : victims(at, TRAIL_RADIUS, 2)) {
                if (chilled.getOrDefault(e.getUUID(), 0L) > now) continue;
                chilled.put(e.getUUID(), now + 20);
                strike(e, Element.ICE, TRAIL_DAMAGE);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), this);
            }
        }
        if (trail.isEmpty()) chilled.clear();
    }

    /** Ends as soon as the target gets away, or the boss is hurt enough. Only life really lost feeds it. */
    private void drain(ServerLevel level, int tick, @Nullable LivingEntity target) {
        int warning = Action.DRAIN.warning;
        if (tick == 1) {
            drained = wounded = 0;
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 2, 1.3f);
        }
        if (target == null || !target.isAlive() || distanceTo(target) > DRAIN_RANGE || !hasLineOfSight(target) || wounded >= getMaxHealth() * DRAIN_BREAK) {
            playSound(SoundEvents.FIRE_EXTINGUISH, 2, 0.6f);
            finish();
            return;
        }
        face(target, 30);
        Vec3 hand = new Vec3(getX(), getY(0.7), getZ()), heart = target.getBoundingBox().getCenter();
        if (tick <= warning) {
            if (tick % 4 == 0) SpellFx.line(level, ParticleTypes.WITCH, hand, heart, 1.2);
            return;
        }
        int passed = tick - warning;
        if (passed > DRAIN_PULSE * DRAIN_PULSES) return;
        if (tick % 2 == 0) SpellFx.line(level, ParticleTypes.SOUL_FIRE_FLAME, heart, hand, 0.4);
        if (passed % DRAIN_PULSE != 0) return;
        float before = target.getHealth();
        strike(target, Element.DARKNESS, DRAIN_DAMAGE);
        float healing = Math.min(MAX_DRAIN_HEALING - drained, Math.max(0, before - target.getHealth()) * DRAIN_HEALING);
        if (healing > 0) {
            drained += healing;
            heal(healing);
        }
        SpellFx.sound(level, heart, SoundEvents.WARDEN_HEARTBEAT, 2, 1.2f);
        if (passed == DRAIN_PULSE * DRAIN_PULSES) release();
    }

    private void raise(ServerLevel level, int tick, @Nullable LivingEntity target) {
        int warning = Action.RAISE.warning;
        if (tick == 1) {
            findRoom(level, Math.min(isUnbound() ? 5 : 3, MAX_SERVANTS - servants.size()));
            for (Vec3 at : marks) level.addFreshEntity(SpellVisual.arcane(level, at, warning, 2.4f, ArcaneBolt.color(Element.ARCANE)));
            playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 2, 0.5f);
        }
        if (tick != warning) return;
        for (Vec3 at : marks) {
            ArcaneEcho echo = servants.size() >= MAX_SERVANTS ? null : ModEntities.ARCANE_ECHO.get().create(level);
            if (echo == null) break;
            echo.moveTo(at.x, at.y, at.z, getYRot(), 0);
            echo.finalizeSpawn(level, level.getCurrentDifficultyAt(echo.blockPosition()), MobSpawnType.MOB_SUMMONED, null, null);
            echo.serve(this);
            echo.setTarget(target);
            if (!level.addFreshEntity(echo)) continue;
            servants.put(echo.getUUID(), level.getGameTime() + ArcaneEcho.LIFETIME);
            SpellFx.around(level, ParticleTypes.END_ROD, echo, 14, 0.05);
        }
        playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 3, 0.5f);
        release();
    }

    /** Free ground around it, in its sight. */
    private void findRoom(ServerLevel level, int wanted) {
        for (int attempt = 0; attempt < 50 && marks.size() < wanted; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2, r = 3 + random.nextDouble() * 5, x = getX() + Math.cos(angle) * r, z = getZ() + Math.sin(angle) * r;
            var ground = Ground.find(level, x, getY(), z, 3);
            if (ground.isEmpty()) continue;
            Vec3 at = new Vec3(x, ground.getAsDouble(), z);
            boolean free = level.noCollision(ModEntities.ARCANE_ECHO.get().getAABB(at.x, at.y + 0.05, at.z));
            if (free && marks.stream().noneMatch(o -> o.distanceTo(at) < 2) && Targeting.clipBlocks(this, getEyePosition(), at.add(0, 1, 0)).getType() == HitResult.Type.MISS) marks.add(at);
        }
    }

    /** Forgets the servants that died. One that cannot be found may only be far away. */
    private void count(ServerLevel level) {
        if (servants.isEmpty()) return;
        servants.entrySet().removeIf(entry -> {
            Entity servant = level.getEntity(entry.getKey());
            return entry.getValue() <= level.getGameTime() || servant != null && !servant.isAlive();
        });
    }

    /** Servants not known to be dead. */
    public Set<UUID> servants() { return Set.copyOf(servants.keySet()); }

    /** It follows the target until its direction is marked on the ground, and not a moment longer. */
    private void annihilation(ServerLevel level, int tick, @Nullable LivingEntity target) {
        int warning = warning(Action.ANNIHILATION), lock = warning - LOCK;
        if (tick <= warning) SupremeArts.gather(level, this, tick, (double) tick / warning);
        if (tick <= lock) {
            face(target, 40);
            if (tick != lock) return;
            Vec3 aim = target == null ? Vec3.directionFromRotation(0, getYRot()) : target.getBoundingBox().getCenter().subtract(position().add(0, SupremeArts.AXIS, 0));
            aimYaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
            aimPitch = SupremeArts.limitPitch(target == null || target.onGround() && Math.abs(target.getY() - getY()) < 2 ? 0 : (float) -Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance())));
            visuals = new SpellVisual[]{SupremeArts.mark(level, this, aimYaw, LOCK)};
        }
        setYRot(aimYaw);
        yBodyRot = yHeadRot = aimYaw;
        if (tick != warning) return;
        SupremeArts.annihilate(level, this, aimYaw, aimPitch, scaled(ANNIHILATION_DAMAGE), ArcaneCreature::isOutsider);
        swing(InteractionHand.MAIN_HAND, true);
        release();
    }

    /** Lightning and light in turns, each one where the target was a moment before, and never on the last one. */
    private void storm(ServerLevel level, int tick, @Nullable LivingEntity target) {
        face(target, 10);
        int warning = Action.STORM.warning;
        if (tick == 1) playSound(SoundEvents.TRIDENT_THUNDER, 2, 0.8f);
        if ((tick - 1) % STORM_PAUSE == 0 && marks.size() < STORMS) {
            Vec3 at = target == null ? position() : target.position();
            if (!marks.isEmpty()) {
                Vec3 last = marks.get(marks.size() - 1), away = at.subtract(last).multiply(1, 0, 1);
                if (away.length() < STORM_RADIUS * 2) at = last.add((away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0).yRot(random.nextFloat() * 6.28f) : away.normalize()).scale(STORM_RADIUS * 2));
            }
            marks.add(ground(at));
            level.addFreshEntity(SpellVisual.arcane(level, marks.get(marks.size() - 1), warning, (float) STORM_RADIUS * 2, ArcaneBolt.color(marks.size() % 2 == 1 ? Element.LIGHTNING : Element.LIGHT)));
        }
        int passed = tick - warning - 1, i = passed / STORM_PAUSE;
        if (passed < 0 || passed % STORM_PAUSE != 0 || i >= marks.size()) return;
        Vec3 at = marks.get(i);
        boolean lightning = i % 2 == 0;
        for (LivingEntity e : victims(at, STORM_RADIUS, 10)) strike(e, lightning ? Element.LIGHTNING : Element.LIGHT, STORM_DAMAGE);
        if (lightning) for (int k = 0; k < 3; k++) SpellFx.arc(level, ParticleTypes.ELECTRIC_SPARK, at.add(0, 14, 0), at);
        else level.addFreshEntity(SpellVisual.pillar(level, at, 10, (float) STORM_RADIUS * 2));
        SpellFx.sound(level, at, lightning ? SoundEvents.LIGHTNING_BOLT_IMPACT : SoundEvents.BEACON_DEACTIVATE, 1.5f, lightning ? 1.2f : 1.7f);
        if (i == STORMS - 1) release();
    }

    /** From where it began, wherever the boss is pushed meanwhile. */
    private void judgement(ServerLevel level, int tick) {
        int warning = Action.JUDGEMENT.warning;
        if (tick == 1) {
            mark = position();
            visuals = SupremeArts.circles(level, mark, getYRot(), warning);
            swing(InteractionHand.MAIN_HAND, true);
        }
        if (tick <= warning) SupremeArts.converge(level, mark, tick, (double) tick / warning);
        if (tick != warning) return;
        SupremeArts.judge(level, this, mark, scaled(JUDGEMENT_DAMAGE), ArcaneCreature::isOutsider);
        release();
    }

    private void endBarrier() {
        if (!hasBarrier()) return;
        barrierTicks = 0;
        entityData.set(BARRIER, false);
        cooldowns[Action.BARRIER.ordinal()] = Action.BARRIER.cooldown;
        playSound(SoundEvents.GLASS_BREAK, 2, 0.6f);
    }

    /** For the tests. */
    public int barrierTicks() { return barrierTicks; }

    // ------------------------------------------------------------------ movement

    /** Goes for the target whenever it is doing nothing else, and walks around it while its sword is not ready. */
    private final class ChaseGoal extends Goal {
        private int recalculate;

        ChaseGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() { return action() == Action.NONE && getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { getNavigation().stop(); }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            if (--recalculate > 0) return;
            recalculate = 6;
            if (distanceTo(target) > SLASH_REACH - 1.5 || !hasLineOfSight(target)) getNavigation().moveTo(target, isUnbound() ? 1.25 : 1.1);
            else if (!isReady(Action.SLASH) && getNavigation().isDone() && random.nextInt(3) == 0) {
                Vec3 side = position().subtract(target.position()).multiply(1, 0, 1).yRot(random.nextBoolean() ? 0.7f : -0.7f).add(target.position());
                getNavigation().moveTo(side.x, getY(), side.z, 1);
            } else if (isReady(Action.SLASH)) getNavigation().stop();
        }
    }

    // ------------------------------------------------------------------ boss

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel level) {
            updateBar(level);
            return;
        }
        if (shownAction != entityData.get(ACTION)) {
            shownAction = entityData.get(ACTION);
            shownTicks = 0;
        } else shownTicks++;
        if (isUnbound()) unboundTicks++;
        raisedBefore = raised;
        raised = Mth.clamp(raised + (action() == Action.NONE || shownTicks > warning(action()) ? -0.2f : 0.1f), 0, 1);
        if (random.nextInt(isUnbound() ? 1 : 3) == 0) level().addParticle(random.nextInt(3) == 0 ? ParticleTypes.END_ROD : ParticleTypes.WITCH, getRandomX(1), getRandomY(), getRandomZ(1), 0, 0.02, 0);
    }

    @Override public float raisedArms(float partialTick) { return Mth.lerp(partialTick, raisedBefore, raised); }
    @Override public boolean isGuarding() { return hasBarrier(); }
    /** Its wing is on the other side. */
    @Override public boolean isLeftHanded() { return true; }
    /** For the model: ticks since the current action began. */
    public int shownTicks() { return shownTicks; }
    /** For the model: 0 to 1 while it changes, and 1 ever after. */
    public float unboundProgress() { return Math.min(1, unboundTicks / 30f); }
    /** Seen from afar over the citadel. */
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 160 * 160; }

    private void updateBar(ServerLevel level) {
        for (ServerPlayer player : List.copyOf(bar.getPlayers())) if (player.isRemoved() || !isNear(player)) bar.removePlayer(player);
        for (ServerPlayer player : level.players()) if (isNear(player)) bar.addPlayer(player);
        bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
    }

    private boolean isNear(ServerPlayer player) { return isAwake() && player.level() == level() && player.closerThan(this, getTarget() == player || getLastHurtByMob() == player ? FIGHT_RANGE : BAR_RANGE); }

    private void nameBar() {
        bar.setName(isUnbound() ? Component.translatable("entity.ancientarcana.the_first_arcanist.unbound", getDisplayName()) : getDisplayName());
        bar.setColor(isUnbound() ? BossEvent.BossBarColor.WHITE : BossEvent.BossBarColor.PURPLE);
    }

    /** For the tests. */
    public Component barName() { return bar.getName(); }

    @Override
    public void remove(RemovalReason reason) {
        // An unloaded boss is alive; one that was killed or erased is not.
        if (reason.shouldDestroy()) free();
        bar.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    public void die(DamageSource source) {
        // Whoever stood there, however it died.
        Set<ServerPlayer> witnesses = new HashSet<>(bar.getPlayers());
        if (getKillCredit() instanceof ServerPlayer player) witnesses.add(player);
        super.die(source);
        if (!dead) return;
        free();
        for (ServerPlayer player : witnesses) ModAdvancements.award(player, ModAdvancements.FIRST_ARCANIST);
    }

    private void free() {
        for (SpellVisual visual : visuals) visual.discard();
        if (level() instanceof ServerLevel level) CitadelData.get(level).bossGone(level, citadel, getUUID());
    }

    @Override
    protected void tickDeath() {
        super.tickDeath();
        if (level() instanceof ServerLevel level) level.sendParticles(deathTime % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.WITCH, getX(), getY(0.5), getZ(), 12, 0.5, 1.2, 0.5, 0.15);
    }

    /** Whatever killed it, somebody earned it. */
    @Override protected boolean isAlwaysExperienceDropper() { return true; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override protected boolean canRide(Entity vehicle) { return false; }
    @Override public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) { return true; }
    @Override protected SoundEvent getAmbientSound() { return bar.getPlayers().isEmpty() ? null : SoundEvents.ILLUSIONER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.NETHERITE_BLOCK_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.WITHER_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.5f; }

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
        tag.putBoolean("Awake", isAwake());
        tag.putIntArray("Cooldowns", cooldowns);
        tag.putInt("Barrier", barrierTicks);
        tag.putFloat("BarrierLeft", barrierLeft);
        if (citadel != null) tag.put("Citadel", NbtUtils.writeBlockPos(citadel));
        ListTag list = new ListTag();
        servants.forEach((id, until) -> {
            CompoundTag servant = new CompoundTag();
            servant.putUUID("Id", id);
            servant.putLong("Until", until);
            list.add(servant);
        });
        tag.put("Servants", list);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        // Before its health: an empty reserve must not be taken for the first one.
        entityData.set(UNBOUND, tag.getBoolean("Unbound"));
        super.readAdditionalSaveData(tag);
        entityData.set(AWAKE, tag.getBoolean("Awake"));
        int[] saved = tag.getIntArray("Cooldowns");
        System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        barrierTicks = tag.getInt("Barrier");
        barrierLeft = tag.getFloat("BarrierLeft");
        entityData.set(BARRIER, barrierTicks > 0);
        if (tag.contains("Citadel")) citadel = NbtUtils.readBlockPos(tag.getCompound("Citadel"));
        servants.clear();
        for (Tag entry : tag.getList("Servants", Tag.TAG_COMPOUND)) servants.put(((CompoundTag) entry).getUUID("Id"), ((CompoundTag) entry).getLong("Until"));
        nameBar();
    }
}
