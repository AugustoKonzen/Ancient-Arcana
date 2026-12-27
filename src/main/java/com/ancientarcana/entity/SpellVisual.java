package com.ancientarcana.entity;

import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** Temporary decoration of a spell (stone spike, ice block, summoning circle, column of light). It has no gameplay effect. */
public final class SpellVisual extends Entity {
    public enum Kind { SPIKE, ICE, CIRCLE, HALO, PILLAR, RIFT, HANDS, ARCANE, LANE, JUDGEMENT, SWORD, PULSE }

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SpellVisual.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIFETIME = SynchedEntityData.defineId(SpellVisual.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(SpellVisual.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(SpellVisual.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(SpellVisual.class, EntityDataSerializers.INT);

    private LivingEntity follow;

    public SpellVisual(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    private static SpellVisual create(Level level, Vec3 pos, Kind kind, int lifetime, float width, float height) {
        SpellVisual visual = new SpellVisual(ModEntities.SPELL_VISUAL.get(), level);
        visual.setPos(pos);
        visual.setYRot(level.random.nextFloat() * 360);
        visual.entityData.set(KIND, kind.ordinal());
        visual.entityData.set(LIFETIME, lifetime);
        visual.entityData.set(WIDTH, width);
        visual.entityData.set(HEIGHT, height);
        return visual;
    }

    public static SpellVisual spike(Level level, Vec3 pos, int lifetime) {
        return create(level, pos, Kind.SPIKE, lifetime, 1.2f, 2.0f);
    }

    public static SpellVisual ice(Level level, LivingEntity target, int lifetime) {
        SpellVisual visual = create(level, target.position(), Kind.ICE, lifetime, target.getBbWidth() * 1.35f, target.getBbHeight() * 1.1f);
        visual.follow = target;
        return visual;
    }

    public static SpellVisual circle(Level level, Vec3 pos, int lifetime) {
        return create(level, pos, Kind.CIRCLE, lifetime, 1.8f, 0.05f);
    }

    /** Golden, of any size: marks the ground where light is about to fall. */
    public static SpellVisual circle(Level level, Vec3 pos, int lifetime, float width) {
        return create(level, pos, Kind.HALO, lifetime, width, 0.05f);
    }

    /** Column of light. */
    public static SpellVisual pillar(Level level, Vec3 pos, int lifetime, float width) {
        return create(level, pos, Kind.PILLAR, lifetime, width, 12);
    }

    /** Violet, of any size: marks the ground where darkness is about to rise. */
    public static SpellVisual rift(Level level, Vec3 pos, int lifetime, float width) {
        return create(level, pos, Kind.RIFT, lifetime, width, 0.05f);
    }

    /** Spectral hands that come out of a circle of ground. */
    public static SpellVisual hands(Level level, Vec3 pos, int lifetime, float width) {
        return create(level, pos, Kind.HANDS, lifetime, width, 2);
    }

    /** Of any size and color: marks the ground where something is about to happen. */
    public static SpellVisual arcane(Level level, Vec3 pos, int lifetime, float width, int color) {
        SpellVisual visual = create(level, pos, Kind.ARCANE, lifetime, width, 0.05f);
        visual.entityData.set(COLOR, color);
        return visual;
    }

    /** Strip of ground in front of a point. */
    public static SpellVisual lane(Level level, Vec3 pos, float yaw, int lifetime, float width, float length) { return create(level, pos, Kind.LANE, lifetime, width, length).turned(yaw); }

    /** Three circles that close in, inside of the one that marks the limit. */
    public static SpellVisual judgement(Level level, Vec3 pos, int lifetime, float width) { return create(level, pos, Kind.JUDGEMENT, lifetime, width, 0.05f); }

    /** The Godslayer, driven into the ground. */
    public static SpellVisual sword(Level level, Vec3 pos, float yaw, int lifetime) { return create(level, pos, Kind.SWORD, lifetime, 1, 3).turned(yaw); }

    /** Wave of light that opens from the center. */
    public static SpellVisual pulse(Level level, Vec3 pos, int lifetime, float width) { return create(level, pos, Kind.PULSE, lifetime, width, 3); }

    private SpellVisual turned(float yaw) {
        setYRot(yaw);
        return this;
    }

    public int color() { return entityData.get(COLOR); }

    public Kind kind() { return Kind.values()[Math.floorMod(entityData.get(KIND), Kind.values().length)]; }
    public int lifetime() { return entityData.get(LIFETIME); }
    public float visualWidth() { return entityData.get(WIDTH); }
    public float visualHeight() { return entityData.get(HEIGHT); }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        boolean targetFreed = follow != null && (!follow.isAlive() || !follow.hasEffect(ModEffects.FROZEN.get()));
        if (tickCount > lifetime() || targetFreed) discard();
        else if (follow != null) setPos(follow.position());
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(KIND, 0);
        entityData.define(COLOR, 0xFFFFFF);
        entityData.define(LIFETIME, 20);
        entityData.define(WIDTH, 1f);
        entityData.define(HEIGHT, 1f);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public boolean isPickable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
