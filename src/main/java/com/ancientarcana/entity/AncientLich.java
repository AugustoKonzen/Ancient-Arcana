package com.ancientarcana.entity;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.effect.SoulFrailtyEffect;
import com.ancientarcana.magic.Ground;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.spell.Element;
import com.ancientarcana.worldgen.CryptData;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Boss of the Forgotten Crypt. It does one thing at a time, always announced, and rests between special attacks. It prefers some
 * distance and steps back for it, but not forever. Nothing it can be hurt with ever stops working, and it follows wherever it is led.
 */
public final class AncientLich extends Monster implements DarkCreature {
    /** @param cooldown least ticks between the end of one and the next; @param length ticks it is busy; @param warning ticks before the blow */
    public enum Action {
        NONE(0, 0, 0), STRIKE(40, 14, 8), BARRAGE(100, 38, 14), GRASP(200, 30, 24), DRAIN(320, 80, 20), RAISE(400, 38, 30), WARD(480, 12, 12), COLLAPSE(360, 38, 30);

        final int cooldown, length, warning;

        Action(int cooldown, int length, int warning) {
            this.cooldown = cooldown;
            this.length = length;
            this.warning = warning;
        }
    }

    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(AncientLich.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> WARD = SynchedEntityData.defineId(AncientLich.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> UNBOUND = SynchedEntityData.defineId(AncientLich.class, EntityDataSerializers.BOOLEAN);

    /** Life of its servants. */
    public static final int SERVANT_TICKS = 700;
    public static final int MAX_SERVANTS = 6;
    private static final double STRIKE_REACH = 3, GRASP_RADIUS = 4, DRAIN_RANGE = 10, COLLAPSE_RADIUS = 6, UNBOUND_COLLAPSE_RADIUS = 7, NEAR = 6, FAR = 12;
    private static final double BOLT_DAMAGE = 7, GRASP_DAMAGE = 14, DRAIN_DAMAGE = 4, COLLAPSE_DAMAGE = 20, PULL = 0.22;
    /** The shots are farther apart than the pause that follows any wound. */
    private static final int BOLTS = 3, BOLT_PAUSE = 11, DRAIN_PULSE = 10, GRASP_SLOWNESS = 60, WARD_TICKS = 100, WARD_CRACK = 10, GAP = 30, REACTION = 12;
    private static final float WARD_REDUCTION = 0.35f, DRAIN_HEALING = 0.5f, MAX_DRAIN_HEALING = 12, DRAIN_BREAK = 0.03f;
    private static final double HASTE = 0.85;
    /** Its bar is not seen from the galleries, but whoever it fights sees it from farther. */
    private static final int BAR_RANGE = 30, FIGHT_RANGE = 64;

    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    private final int[] cooldowns = new int[Action.values().length];
    private int actionTicks, gap = 40, wardTicks;
    /** Healing given, and wounds taken, in the current drain. */
    private float drained, wounded;
    private Vec3 mark = Vec3.ZERO;
    private Set<UUID> volley = new HashSet<>();
    private List<Vec3> graves = List.of();
    /** Servants not known to be dead, and when each one is gone anyway. Those in unloaded chunks count. */
    private final Map<UUID, Long> servants = new HashMap<>();
    /** Crypt whose sarcophagus waits for its death; null for those summoned elsewhere. */
    @Nullable private BlockPos crypt;
    // Client
    private float raised, raisedBefore;

    public AncientLich(EntityType<? extends AncientLich> type, Level level) {
        super(type, level);
        setMaxUpStep(1);
        xpReward = 300;
        cooldowns[Action.RAISE.ordinal()] = 160;
        cooldowns[Action.DRAIN.ordinal()] = 200;
        cooldowns[Action.WARD.ordinal()] = 120;
        cooldowns[Action.COLLAPSE.ordinal()] = 100;
        setPersistenceRequired();
    }

    /** Health, armor and resistance to knockback are those of The Primordial. */
    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 400).add(Attributes.ATTACK_DAMAGE, 9).add(Attributes.ARMOR, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION, 0);
        entityData.define(WARD, false);
        entityData.define(UNBOUND, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new DistanceGoal());
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, DarkCreature.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public void setCrypt(BlockPos origin) { crypt = origin.immutable(); }

    public Action action() { return Action.values()[Math.floorMod(entityData.get(ACTION), Action.values().length)]; }
    public boolean hasWard() { return entityData.get(WARD); }
    /** Second phase; it never goes back. */
    public boolean isUnbound() { return entityData.get(UNBOUND); }
    @Override public MobType getMobType() { return MobType.UNDEAD; }

    // ------------------------------------------------------------------ choosing

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (!isUnbound() && getHealth() <= getMaxHealth() / 2) unbind(level);
        for (int i = 0; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (gap > 0) gap--;
        if (wardTicks > 0 && --wardTicks == 0) endWard();
        count(level);
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || target.level() != level())) setTarget(target = null);

        if (action() != Action.NONE) {
            perform(level, action(), ++actionTicks, target);
            if (action() != Action.NONE && actionTicks >= action().length) finish();
        } else if (target != null) choose(target);
    }

    private boolean isReady(Action action) { return cooldowns[action.ordinal()] <= 0; }

    /** Forces an attack, for the tests. */
    public void begin(Action action) {
        actionTicks = 0;
        entityData.set(ACTION, action.ordinal());
        getNavigation().stop();
    }

    /** Chooses nothing for a while, for the tests. */
    public void pause() {
        gap = 20;
        cooldowns[Action.STRIKE.ordinal()] = Math.max(20, cooldowns[Action.STRIKE.ordinal()]);
    }

    /** For the tests. */
    public int cooldown(Action action) { return cooldowns[action.ordinal()]; }

    /** The pause before the same attack counts from here; that of the ward, from when it falls. */
    private void finish() {
        Action done = action();
        entityData.set(ACTION, 0);
        actionTicks = 0;
        boolean hastened = isUnbound() && (done == Action.BARRAGE || done == Action.GRASP);
        cooldowns[done.ordinal()] = hastened ? (int) Math.round(done.cooldown * HASTE) : done.cooldown;
        if (done != Action.STRIKE) gap = done == Action.WARD ? REACTION : GAP;
    }

    private void choose(LivingEntity target) {
        double distance = distanceTo(target);
        boolean visible = hasLineOfSight(target);
        if (visible && distance <= STRIKE_REACH + target.getBbWidth() / 2 && isReady(Action.STRIKE) && (gap > 0 || random.nextInt(3) != 0)) {
            begin(Action.STRIKE);
            return;
        }
        if (gap > 0 || !visible) return;
        List<Action> ready = new ArrayList<>();
        if (distance > 3 && distance < 30) add(ready, Action.BARRAGE);
        if (distance < 24) add(ready, Action.GRASP);
        if (distance < DRAIN_RANGE - 1) add(ready, Action.DRAIN);
        if (servants.size() < MAX_SERVANTS - 1) add(ready, Action.RAISE);
        if (hurtTime > 0 && !hasWard()) add(ready, Action.WARD);
        // Whoever its hands still hold could not run out of it.
        if (distance < 12 && !target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) add(ready, Action.COLLAPSE);
        if (!ready.isEmpty()) begin(ready.get(random.nextInt(ready.size())));
    }

    private void add(List<Action> ready, Action action) { if (isReady(action)) ready.add(action); }

    // ------------------------------------------------------------------ attacks

    private void perform(ServerLevel level, Action action, int tick, @Nullable LivingEntity target) {
        switch (action) {
            case STRIKE -> {
                if (tick < action.warning) face(target, 20);
                if (tick == 1) playSound(SoundEvents.ARMOR_EQUIP_CHAIN, 1.5f, 0.6f);
                if (tick == action.warning) strike(level);
            }
            case BARRAGE -> barrage(level, tick, target);
            case GRASP -> grasp(level, tick, target);
            case DRAIN -> drain(level, tick, target);
            case RAISE -> raise(level, tick, target);
            case WARD -> {
                if (tick == 1) playSound(SoundEvents.BONE_BLOCK_PLACE, 2, 0.5f);
                if (tick == action.warning) {
                    wardTicks = WARD_TICKS;
                    entityData.set(WARD, true);
                    playSound(SoundEvents.WITHER_SKELETON_HURT, 2, 0.5f);
                }
            }
            case COLLAPSE -> collapse(level, tick, target);
            default -> {}
        }
    }

    private void face(@Nullable Entity target, float turn) {
        if (target == null) return;
        lookAt(target, turn, 40);
        yBodyRot = yHeadRot = getYRot();
    }

    private static float scaled(double damage) { return (float) (damage * AAConfig.LICH_POWER.get()); }

    private List<LivingEntity> victims(AABB box) { return level().getEntitiesOfClass(LivingEntity.class, box, DarkCreature::isOutsider); }

    private boolean blight(LivingEntity target, double damage) { return target.hurt(Targeting.damage(Element.DARKNESS, this, this), scaled(damage)); }

    /** Those on a circle of ground that no wall hides from its center. */
    private List<LivingEntity> victims(Vec3 center, double radius, double height) {
        return victims(new AABB(center, center).inflate(radius, 1, radius).expandTowards(0, height, 0)).stream()
                .filter(e -> e.position().subtract(center).horizontalDistance() <= radius
                        && Targeting.clipBlocks(this, center.add(0, 1, 0), e.getEyePosition()).getType() == HitResult.Type.MISS).toList();
    }

    private void strike(ServerLevel level) {
        swing(InteractionHand.MAIN_HAND);
        Vec3 facing = Vec3.directionFromRotation(0, getYRot());
        for (LivingEntity e : victims(getBoundingBox().inflate(STRIKE_REACH))) {
            Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
            boolean inFront = to.lengthSqr() < 1 || to.normalize().dot(facing) > 0.5;
            if (inFront && to.length() <= STRIKE_REACH + e.getBbWidth() / 2 && hasLineOfSight(e)) e.hurt(damageSources().mobAttack(this), scaled(getAttributeValue(Attributes.ATTACK_DAMAGE)));
        }
        SpellFx.sound(level, position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.5f);
    }

    /** Each shot goes where the target is at that moment. */
    private void barrage(ServerLevel level, int tick, @Nullable LivingEntity target) {
        face(target, 30);
        Vec3 from = new Vec3(getX(), getY(0.75), getZ());
        int warning = Action.BARRAGE.warning;
        if (tick == 1) {
            volley = new HashSet<>();
            playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 2, 0.6f);
        }
        if (tick < warning) level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, from.x, from.y + 1, from.z, 4, 0.4, 0.2, 0.4, 0.01);
        int shot = tick - warning;
        if (target == null || shot < 0 || shot % BOLT_PAUSE != 0 || shot / BOLT_PAUSE >= BOLTS) return;
        DarkBolt bolt = new DarkBolt(this, scaled(BOLT_DAMAGE), volley);
        Vec3 aim = target.getBoundingBox().getCenter().subtract(from);
        bolt.setPos(from);
        bolt.shoot(aim.x, aim.y, aim.z, 1.1f, 0);
        level.addFreshEntity(bolt);
        swing(InteractionHand.MAIN_HAND);
        playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 2, 0.6f);
    }

    private void grasp(ServerLevel level, int tick, @Nullable LivingEntity target) {
        face(target, 10);
        int warning = Action.GRASP.warning;
        if (tick == 1) {
            Vec3 at = target == null ? position() : target.position();
            mark = new Vec3(at.x, Ground.find(level, at.x, at.y, at.z, 6).orElse(at.y), at.z);
            level.addFreshEntity(SpellVisual.rift(level, mark, warning, (float) GRASP_RADIUS * 2));
            SpellFx.sound(level, mark, SoundEvents.SOUL_ESCAPE, 3, 0.5f);
        }
        if (tick != warning) return;
        level.addFreshEntity(SpellVisual.hands(level, mark, 14, (float) GRASP_RADIUS * 2));
        SpellFx.sound(level, mark, SoundEvents.EVOKER_FANGS_ATTACK, 1.5f, 0.5f);
        for (LivingEntity e : victims(mark, GRASP_RADIUS, 2.5)) {
            if (!blight(e, GRASP_DAMAGE)) continue;
            SoulFrailtyEffect.add(e, this);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, GRASP_SLOWNESS, 1), this);
        }
    }

    /** Ends as soon as the target gets away, or the lich is hurt enough. Only life really lost feeds it. */
    private void drain(ServerLevel level, int tick, @Nullable LivingEntity target) {
        int warning = Action.DRAIN.warning;
        if (tick == 1) {
            drained = wounded = 0;
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 1.5f, 1.4f);
        }
        if (target == null || !target.isAlive() || distanceTo(target) > DRAIN_RANGE || !hasLineOfSight(target) || wounded >= getMaxHealth() * DRAIN_BREAK) {
            playSound(SoundEvents.FIRE_EXTINGUISH, 1.5f, 0.6f);
            finish();
            return;
        }
        face(target, 30);
        Vec3 hand = new Vec3(getX(), getY(0.75), getZ()), heart = target.getBoundingBox().getCenter();
        if (tick <= warning) {
            if (tick % 4 == 0) SpellFx.line(level, ParticleTypes.WITCH, hand, heart, 1.2);
            return;
        }
        if (tick % 2 == 0) SpellFx.line(level, ParticleTypes.SOUL_FIRE_FLAME, heart, hand, 0.4);
        if ((tick - warning) % DRAIN_PULSE != 0) return;
        float before = target.getHealth();
        blight(target, DRAIN_DAMAGE);
        float healing = Math.min(MAX_DRAIN_HEALING - drained, Math.max(0, before - target.getHealth()) * DRAIN_HEALING);
        if (healing > 0) {
            drained += healing;
            heal(healing);
        }
        SpellFx.sound(level, heart, SoundEvents.WARDEN_HEARTBEAT, 2, 1.2f);
    }

    private void raise(ServerLevel level, int tick, @Nullable LivingEntity target) {
        int warning = Action.RAISE.warning;
        if (tick == 1) {
            graves = findGraves(level, Math.min(isUnbound() ? 4 : 3, MAX_SERVANTS - servants.size()));
            for (Vec3 at : graves) level.addFreshEntity(SpellVisual.rift(level, at, warning, 1.8f));
            playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 2, 0.6f);
        }
        if (tick != warning) return;
        for (int i = 0; i < graves.size() && servants.size() < MAX_SERVANTS; i++) {
            Mob servant = (i % 3 == 1 ? ModEntities.RESTLESS_SOUL : ModEntities.CRYPT_KNIGHT).get().create(level);
            if (servant == null) continue;
            Vec3 at = graves.get(i);
            servant.moveTo(at.x, at.y, at.z, getYRot(), 0);
            servant.finalizeSpawn(level, level.getCurrentDifficultyAt(servant.blockPosition()), MobSpawnType.MOB_SUMMONED, null, null);
            ((LichServant) servant).serve(this);
            servant.setTarget(target);
            if (!level.addFreshEntity(servant)) continue;
            servants.put(servant.getUUID(), level.getGameTime() + SERVANT_TICKS);
            SpellFx.around(level, ParticleTypes.SCULK_SOUL, servant, 12, 0.03);
        }
        playSound(SoundEvents.SOUL_ESCAPE, 3, 0.5f);
    }

    /** Free ground around it, in its sight. */
    private List<Vec3> findGraves(ServerLevel level, int wanted) {
        List<Vec3> found = new ArrayList<>();
        for (int attempt = 0; attempt < 40 && found.size() < wanted; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2, r = 2.5 + random.nextDouble() * 3.5, x = getX() + Math.cos(angle) * r, z = getZ() + Math.sin(angle) * r;
            var ground = Ground.find(level, x, getY(), z, 3);
            if (ground.isEmpty()) continue;
            Vec3 at = new Vec3(x, ground.getAsDouble(), z);
            boolean free = level.noCollision(ModEntities.CRYPT_KNIGHT.get().getAABB(at.x, at.y + 0.05, at.z));
            if (free && found.stream().noneMatch(o -> o.distanceTo(at) < 1.5) && Targeting.clipBlocks(this, getEyePosition(), at.add(0, 1, 0)).getType() == HitResult.Type.MISS) found.add(at);
        }
        return found;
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

    /** On this side of the target, so that it can always be run out of. */
    private void collapse(ServerLevel level, int tick, @Nullable LivingEntity target) {
        int warning = Action.COLLAPSE.warning;
        double radius = isUnbound() ? UNBOUND_COLLAPSE_RADIUS : COLLAPSE_RADIUS;
        if (tick == 1) {
            Vec3 to = target == null ? Vec3.ZERO : target.position().subtract(position());
            double distance = to.length();
            Vec3 at = distance < 3 ? position() : position().add(to.scale((distance - 3) / distance));
            mark = new Vec3(at.x, Ground.find(level, at.x, at.y, at.z, 6).orElse(at.y), at.z);
            level.addFreshEntity(SpellVisual.rift(level, mark, warning, (float) radius * 2));
            SpellFx.sound(level, mark, SoundEvents.WARDEN_SONIC_CHARGE, 3, 0.6f);
        }
        if (tick < warning) {
            double left = radius * (1 - (double) tick / warning);
            SpellFx.ring(level, ParticleTypes.WITCH, mark.add(0, 0.3, 0), left, 4 + (int) (left * 4));
            if (tick % 8 == 4) for (LivingEntity e : victims(mark, radius, 3)) pull(e);
        }
        if (tick != warning) return;
        for (LivingEntity e : victims(mark, radius, 4)) blight(e, COLLAPSE_DAMAGE);
        for (double r = 1; r <= radius; r++) SpellFx.ring(level, ParticleTypes.SOUL_FIRE_FLAME, mark.add(0, 0.2, 0), r, (int) (r * 10));
        level.sendParticles(ParticleTypes.EXPLOSION, mark.x, mark.y + 1, mark.z, 10, radius / 3, 0.5, radius / 3, 0);
        SpellFx.sound(level, mark, SoundEvents.GENERIC_EXPLODE, 2, 0.6f);
    }

    private void pull(LivingEntity target) {
        Vec3 to = mark.subtract(target.position()).multiply(1, 0, 1);
        double strength = PULL * (1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (to.length() < 0.8 || strength <= 0) return;
        Vec3 motion = to.normalize().scale(strength);
        // Replaces the horizontal motion: added again and again it would throw the target.
        target.setDeltaMovement(motion.x, target.getDeltaMovement().y, motion.z);
        target.hurtMarked = true;
    }

    // ------------------------------------------------------------------ ward

    /** A pulse of Life Drain wears it out sooner. */
    public void crackWard() {
        if (wardTicks <= 0) return;
        wardTicks = Math.max(0, wardTicks - WARD_CRACK);
        if (wardTicks == 0) endWard();
        else playSound(SoundEvents.BONE_BLOCK_BREAK, 1.5f, 1.2f);
    }

    /** For the tests. */
    public int wardTicks() { return wardTicks; }

    private void endWard() {
        entityData.set(WARD, false);
        cooldowns[Action.WARD.ordinal()] = Action.WARD.cooldown;
        playSound(SoundEvents.BONE_BLOCK_BREAK, 2, 0.6f);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (hasWard() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) amount *= 1 - WARD_REDUCTION;
        float before = getHealth();
        boolean hurt = super.hurt(source, amount);
        if (action() == Action.DRAIN) wounded += Math.max(0, before - getHealth());
        return hurt;
    }

    private void unbind(ServerLevel level) {
        entityData.set(UNBOUND, true);
        nameBar();
        for (int i = 1; i <= 4; i++) SpellFx.ring(level, ParticleTypes.SOUL_FIRE_FLAME, position().add(0, i * 0.7, 0), i, i * 14);
        SpellFx.around(level, ParticleTypes.SCULK_SOUL, this, 60, 0.1);
        SpellFx.sound(level, position(), SoundEvents.WITHER_SPAWN, 1.5f, 1.3f);
    }

    // ------------------------------------------------------------------ movement

    /** Looks for a middle distance on foot whenever it is doing nothing else. After a while of stepping back it stands and fights. */
    private final class DistanceGoal extends Goal {
        private static final int RETREAT = 70, STAND = 120;
        private int recalculate, retreat = RETREAT;

        DistanceGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() { return action() == Action.NONE && getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { getNavigation().stop(); }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            double distance = distanceTo(target);
            // Below zero it does not retreat; it counts up again meanwhile.
            if (retreat < 0) {
                if (++retreat == 0) retreat = RETREAT;
            } else if (distance < NEAR && --retreat <= 0) retreat = -STAND;
            if (--recalculate > 0) return;
            recalculate = 10;
            if (distance > FAR || !hasLineOfSight(target)) getNavigation().moveTo(target, 1.1);
            else if (distance < NEAR && retreat > 0) {
                Vec3 away = DefaultRandomPos.getPosAway(AncientLich.this, 9, 4, target.position());
                // Cornered: it fights where it is.
                if (away == null || !getNavigation().moveTo(away.x, away.y, away.z, 1.15)) retreat = -STAND;
            } else if (retreat < 0 && distance > STRIKE_REACH) getNavigation().moveTo(target, 1);
            else if (getNavigation().isDone() && random.nextInt(4) == 0) {
                Vec3 side = position().subtract(target.position()).multiply(1, 0, 1).yRot(random.nextBoolean() ? 0.5f : -0.5f).add(target.position());
                getNavigation().moveTo(side.x, getY(), side.z, 0.9);
            }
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
        raisedBefore = raised;
        raised = Mth.clamp(raised + (action() == Action.NONE ? -0.15f : 0.12f), 0, 1);
        if (random.nextInt(isUnbound() ? 1 : 3) == 0) level().addParticle(isUnbound() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SOUL, getRandomX(0.9), getRandomY(), getRandomZ(0.9), 0, 0.02, 0);
    }

    @Override public float raisedArms(float partialTick) { return Mth.lerp(partialTick, raisedBefore, raised); }
    @Override public boolean isGuarding() { return hasWard(); }

    private void updateBar(ServerLevel level) {
        for (ServerPlayer player : List.copyOf(bar.getPlayers())) if (player.isRemoved() || !isNear(player)) bar.removePlayer(player);
        for (ServerPlayer player : level.players()) if (isNear(player)) bar.addPlayer(player);
        bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
    }

    private boolean isNear(ServerPlayer player) { return player.level() == level() && player.closerThan(this, getTarget() == player ? FIGHT_RANGE : BAR_RANGE); }

    private void nameBar() {
        bar.setName(isUnbound() ? Component.translatable("entity.ancientarcana.ancient_lich.unbound", getDisplayName()) : getDisplayName());
        bar.setColor(isUnbound() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
    }

    /** For the tests. */
    public Component barName() { return bar.getName(); }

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
        if (level() instanceof ServerLevel level) CryptData.get(level).bossGone(level, crypt, getUUID());
    }

    @Override
    protected void tickDeath() {
        super.tickDeath();
        if (level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.SCULK_SOUL, getX(), getY(0.5), getZ(), 8, 0.4, 1, 0.4, 0.1);
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override protected boolean canRide(Entity vehicle) { return false; }
    @Override protected SoundEvent getAmbientSound() { return bar.getPlayers().isEmpty() ? null : SoundEvents.WITHER_SKELETON_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WITHER_SKELETON_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.WITHER_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.6f; }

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
        tag.putInt("Ward", wardTicks);
        if (crypt != null) tag.put("Crypt", NbtUtils.writeBlockPos(crypt));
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
        super.readAdditionalSaveData(tag);
        entityData.set(UNBOUND, tag.getBoolean("Unbound"));
        int[] saved = tag.getIntArray("Cooldowns");
        System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        wardTicks = tag.getInt("Ward");
        entityData.set(WARD, wardTicks > 0);
        if (tag.contains("Crypt")) crypt = NbtUtils.readBlockPos(tag.getCompound("Crypt"));
        servants.clear();
        for (Tag entry : tag.getList("Servants", Tag.TAG_COMPOUND)) servants.put(((CompoundTag) entry).getUUID("Id"), ((CompoundTag) entry).getLong("Until"));
        nameBar();
    }
}
