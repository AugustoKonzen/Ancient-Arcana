package com.ancientarcana.entity;

import com.ancientarcana.block.PrimordialAltarBlock;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.magic.Ground;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.SpellScheduler;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.worldgen.TempleSeals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Boss of the Elemental Temple. It changes affinity during the fight, and with it the special attack, but nothing it
 * can be hurt with stops working. Left alone, it returns to its place and recovers.
 */
public final class ThePrimordial extends ElementalConstruct {
    /** Length of the rebirth, during which it rises from the ground and cannot be hurt. */
    public static final int REBIRTH_TICKS = 120;
    private static final EntityDataAccessor<Integer> REBIRTH = SynchedEntityData.defineId(ThePrimordial.class, EntityDataSerializers.INT);
    private static final int TERRITORY = 26, FORGET_TICKS = 200;
    /** The chamber is 37 blocks across, and its ceiling is below the hall. */
    private static final int BAR_RANGE = 40, BAR_HEIGHT = 18;
    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    @Nullable private BlockPos home;
    private int affinityTicks, idleTicks;
    /** Center of the chamber it belongs to, where the altar appears when it dies; null for those summoned elsewhere. */
    @Nullable private BlockPos throne;

    public ThePrimordial(EntityType<? extends ThePrimordial> type, Level level) {
        super(type, level);
        setMaxUpStep(1);
        xpReward = 300;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 400).add(Attributes.ATTACK_DAMAGE, 14).add(Attributes.ARMOR, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.ATTACK_KNOCKBACK, 1.5).add(Attributes.FOLLOW_RANGE, 40);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.8));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(REBIRTH, 0);
    }

    /** Makes a chamber its own. Each temple has its boss and its altar, whatever happens in the others. */
    public void settle(BlockPos throne) {
        this.throne = home = throne.immutable();
        moveTo(throne.getX() + 0.5, throne.getY(), throne.getZ() + 0.5, 0, 0);
        restrictTo(home, TERRITORY);
        setPersistenceRequired();
    }

    // ------------------------------------------------------------------ rebirth

    /** Called by the altar, which gives its place to the boss. */
    public static void rebirth(ServerLevel level, BlockPos altar) {
        ThePrimordial boss = ModEntities.PRIMORDIAL.get().create(level);
        if (boss == null) return;
        boss.settle(altar);
        boss.entityData.set(REBIRTH, REBIRTH_TICKS);
        level.addFreshEntity(boss);
        SpellFx.sound(level, boss.position(), SoundEvents.END_PORTAL_SPAWN, 1, 0.5f);
    }

    public boolean isRising() { return entityData.get(REBIRTH) > 0; }
    /** From 0, buried, to 1, standing. */
    public float risen(float partialTick) { return isRising() ? Mth.clamp(1 - (entityData.get(REBIRTH) - partialTick) / REBIRTH_TICKS, 0, 1) : 1; }

    @Override protected boolean isImmobile() { return isRising() || super.isImmobile(); }
    @Override public boolean isPushable() { return !isRising() && super.isPushable(); }
    @Override public boolean isInvulnerableTo(DamageSource source) { return isRising() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(source); }

    /** Everybody near sees the health, whether or not the boss sees them; those in the hall above do not. */
    private void updateBar(ServerLevel level) {
        for (ServerPlayer player : List.copyOf(bar.getPlayers())) if (player.isRemoved() || !isNear(player)) bar.removePlayer(player);
        for (ServerPlayer player : level.players()) if (isNear(player)) bar.addPlayer(player);
        bar.setColor(affinity().bar);
        bar.setProgress(isRising() ? risen(0) : Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
    }

    private boolean isNear(ServerPlayer player) {
        double up = player.getY() - getY();
        return player.level() == level() && up > -8 && up < BAR_HEIGHT && player.position().subtract(position()).horizontalDistanceSqr() < BAR_RANGE * BAR_RANGE;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel level) updateBar(level);
        if (!isRising()) return;
        if (level() instanceof ServerLevel level) rise(level);
        else {
            // The ground breaks around it.
            BlockState ground = level().getBlockState(blockPosition().below());
            if (!ground.isAir()) for (int i = 0; i < 6; i++) {
                double angle = random.nextDouble() * Math.PI * 2, r = 1 + random.nextDouble();
                level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX() + Math.cos(angle) * r, getY() + 0.1, getZ() + Math.sin(angle) * r, 0, 0.3, 0);
            }
        }
    }

    private void rise(ServerLevel level) {
        int left = entityData.get(REBIRTH) - 1, passed = REBIRTH_TICKS - left;
        entityData.set(REBIRTH, left);
        setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
        // The five elements arrive one after the other, faster and faster.
        if (passed % 12 == 1) {
            Affinity next = Affinity.byIndex(passed / 12);
            setAffinity(next);
            double angle = Math.PI * 2 * next.ordinal() / 5 - Math.PI / 2;
            Vec3 from = position().add(Math.cos(angle) * 13, 6, Math.sin(angle) * 13);
            SpellFx.line(level, next.particle, from, position().add(0, 2, 0), 0.4);
            SpellFx.sound(level, position(), SoundEvents.BEACON_POWER_SELECT, 1.5f, 0.5f + passed / 120f);
        }
        if (passed % 4 == 0) SpellFx.ring(level, affinity().particle, position().add(0, 0.2, 0), 5 * left / (double) REBIRTH_TICKS + 1, 30);
        if (passed % 20 == 10) SpellFx.sound(level, position(), SoundEvents.DEEPSLATE_BREAK, 2, 0.5f);
        if (left > 0) return;
        // Standing: whoever is near is thrown back, unharmed.
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6, 2, 6), e -> !(e instanceof ElementalCreature))) Affinity.push(e, this, 1.2, 0.4);
        for (Affinity a : Affinity.values()) SpellFx.ring(level, a.particle, position().add(0, 0.3 + a.ordinal() * 0.6, 0), 3 + a.ordinal(), 50);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(0.5), getZ(), 1, 0, 0, 0, 0);
        SpellFx.sound(level, position(), SoundEvents.WITHER_SPAWN, 1, 0.6f);
        cooldown = 40;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!dead || !(level() instanceof ServerLevel level)) return;
        // Those of temples built before the altar existed only remember their home.
        if (throne == null && home != null && TempleSeals.isThrone(level, home)) throne = home;
        if (throne != null) PrimordialAltarBlock.appear(level, throne);
    }

    private boolean enraged() { return getHealth() < getMaxHealth() / 2; }

    // The affinities strike from different distances; stepping away only avoids some of them.
    @Override protected double specialRange() { return affinity() == Affinity.EARTH ? 9 : 22; }
    @Override protected int windupTicks() { return enraged() ? 16 : 22; }
    @Override protected int cooldownTicks() { return enraged() ? 45 : 70; }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (home == null) {
            home = blockPosition();
            restrictTo(home, TERRITORY);
        }
        LivingEntity target = getTarget();
        // Whoever leaves the arena is not followed.
        if (target != null && target.distanceToSqr(Vec3.atCenterOf(home)) > (TERRITORY + 8) * (TERRITORY + 8)) setTarget(target = null);
        // Losing sight of somebody behind a pillar is not the end of the fight.
        boolean company = target != null || bar.getPlayers().stream().anyMatch(p -> p.isAlive() && !p.isSpectator());
        idleTicks = company ? 0 : idleTicks + 1;
        boolean fighting = idleTicks < FORGET_TICKS;
        if (!fighting && tickCount % 10 == 0) heal(4);
        if (fighting && windup == 0 && ++affinityTicks >= AAConfig.BOSS_AFFINITY_SECONDS.get() * 20) changeAffinity();
    }

    private void changeAffinity() {
        affinityTicks = 0;
        setAffinity(Affinity.byIndex(affinity().ordinal() + 1 + random.nextInt(Affinity.values().length - 1)));
        SpellFx.around((ServerLevel) level(), affinity().particle, this, 80, 0.15);
        playSound(SoundEvents.BEACON_POWER_SELECT, 2, 0.6f);
        cooldown = Math.min(cooldown, 20);
    }

    // ------------------------------------------------------------------ special attacks

    @Override
    protected void special(ServerLevel level) {
        switch (affinity()) {
            case FIRE -> volley(enraged() ? 7 : 5, 6);
            case ICE -> {
                volley(3, 5);
                wave(level, Affinity.ICE, 7, 6, false, 0.2);
            }
            case AIR -> {
                wave(level, Affinity.AIR, 12, 4, false, 0.8);
                leap();
            }
            case EARTH -> {
                wave(level, Affinity.EARTH, 9, 10, true, 0.8);
                opponents().forEach(p -> spike(level, p));
            }
            case LIGHTNING -> opponents().forEach(p -> {
                strikeSoon(level, p.position(), 20);
                if (enraged()) SpellScheduler.schedule(15, () -> { if (isAlive() && p.isAlive()) strikeSoon(level, p.position(), 20); });
            });
        }
    }

    private List<Player> opponents() {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(22, 12, 22), p -> p.isAlive() && canAttack(p) && !p.isCreative() && !p.isSpectator());
    }

    /** A fan of bolts centered on the target. */
    private void volley(int count, double damage) {
        LivingEntity target = getTarget();
        if (target == null) return;
        for (int i = 0; i < count; i++) {
            ElementalBolt bolt = new ElementalBolt(this, affinity(), scaled(damage));
            bolt.setPos(getX(), getY(0.7), getZ());
            Vec3 to = target.getEyePosition().add(0, -0.4, 0).subtract(bolt.position()).yRot((float) Math.toRadians((i - (count - 1) / 2.0) * 12));
            bolt.shoot(to.x, to.y, to.z, 1.1f, 1);
            level().addFreshEntity(bolt);
        }
        playSound(SoundEvents.BLAZE_SHOOT, 1.5f, 0.6f);
    }

    private void leap() {
        LivingEntity target = getTarget();
        if (target == null) return;
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
        if (to.lengthSqr() > 1) setDeltaMovement(to.normalize().scale(Math.min(1.2, to.length() * 0.12)).add(0, 0.5, 0));
    }

    /** Marks the spot first, so that whoever keeps moving is not hit. */
    private void spike(ServerLevel level, Player player) {
        var ground = Ground.find(level, player.getX(), player.getY(), player.getZ(), 6);
        if (ground.isEmpty()) return;
        Vec3 at = new Vec3(player.getX(), ground.getAsDouble(), player.getZ());
        level.addFreshEntity(SpellVisual.circle(level, at, 18));
        SpellScheduler.schedule(18, () -> {
            if (!isAlive()) return;
            level.addFreshEntity(SpellVisual.spike(level, at, 20));
            hit(level, Affinity.EARTH, at, 1.2, 8);
        });
    }

    private void strikeSoon(ServerLevel level, Vec3 at, int delay) {
        level.addFreshEntity(SpellVisual.circle(level, at, delay));
        SpellScheduler.schedule(delay, () -> {
            if (!isAlive()) return;
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt != null) {
                bolt.moveTo(at);
                bolt.setVisualOnly(true);
                level.addFreshEntity(bolt);
            }
            hit(level, Affinity.LIGHTNING, at, 1.8, 11);
        });
    }

    private void hit(ServerLevel level, Affinity affinity, Vec3 at, double radius, double damage) {
        level.sendParticles(affinity.particle, at.x, at.y + 0.5, at.z, 40, radius / 2, 0.6, radius / 2, 0.1);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius, 2, radius), e -> !(e instanceof ElementalCreature))) {
            if (e.hurt(Targeting.damage(affinity.element, this, this), scaled(damage)) && affinity == Affinity.EARTH) Targeting.push(e, new Vec3(0, 0.6, 0));
        }
    }

    // ------------------------------------------------------------------ boss

    @Override
    protected void tickDeath() {
        super.tickDeath();
        if (level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.EXPLOSION, getRandomX(1), getRandomY(), getRandomZ(1), 2, 0.3, 0.3, 0.3, 0);
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    /** There is only one in each temple: a moment of peace must not erase it. */
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override protected boolean canRide(net.minecraft.world.entity.Entity vehicle) { return false; }
    @Override protected SoundEvent getAmbientSound() { return !bar.getPlayers().isEmpty() ? SoundEvents.WARDEN_AMBIENT : null; }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    /** For the tests. */
    public boolean showsBarTo(ServerPlayer player) { return bar.isVisible() && bar.getPlayers().contains(player); }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        bar.setName(getDisplayName());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.put("Home", NbtUtils.writeBlockPos(home));
        if (throne != null) tag.put("Throne", NbtUtils.writeBlockPos(throne));
        tag.putInt("Rebirth", entityData.get(REBIRTH));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Home")) restrictTo(home = NbtUtils.readBlockPos(tag.getCompound("Home")), TERRITORY);
        if (tag.contains("Throne")) throne = NbtUtils.readBlockPos(tag.getCompound("Throne"));
        entityData.set(REBIRTH, tag.getInt("Rebirth"));
        if (hasCustomName()) bar.setName(getDisplayName());
    }
}
