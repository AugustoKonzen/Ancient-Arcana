package com.ancientarcana.entity;

import com.ancientarcana.magic.EnergyWave;
import com.ancientarcana.magic.SupremeArts;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.spell.Element;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.function.Predicate;

/** What the Godslayer releases. The rules are those of {@link EnergyWave}; the entity carries it forward and shows it. */
public final class AnnihilationWave extends Entity {
    /** Blocks per tick. */
    public static final double SPEED = 2;
    private static final EntityDataAccessor<Integer> COLUMNS = SynchedEntityData.defineId(AnnihilationWave.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ALIVE = SynchedEntityData.defineId(AnnihilationWave.class, EntityDataSerializers.INT);

    private EnergyWave wave;
    private LivingEntity caster;
    private Predicate<LivingEntity> victims = e -> false;
    private float damage;

    public AnnihilationWave(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public AnnihilationWave(ServerLevel level, LivingEntity caster, Vec3 axis, float yaw, float pitch, float damage, Predicate<LivingEntity> victims) {
        this(ModEntities.ANNIHILATION_WAVE.get(), level);
        this.caster = caster;
        this.damage = damage;
        this.victims = victims;
        moveTo(axis.x, axis.y, axis.z, yaw, pitch);
        wave = new EnergyWave(level, axis, Vec3.directionFromRotation(pitch, yaw), SupremeArts.ANNIHILATION_WIDTH, SupremeArts.ANNIHILATION_HEIGHT);
        entityData.set(COLUMNS, wave.columns());
        entityData.set(ALIVE, wave.alive());
    }

    public int columns() { return entityData.get(COLUMNS); }
    /** Whether that part of the front has not met a wall. */
    public boolean isAlive(int column) { return (entityData.get(ALIVE) >> column & 1) != 0; }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (wave == null || wave.alive() == 0 || wave.distance() >= SupremeArts.ANNIHILATION_RANGE) {
            discard();
            return;
        }
        for (LivingEntity e : wave.advance(Math.min(SPEED, SupremeArts.ANNIHILATION_RANGE - wave.distance()), e -> e != caster && e.isAlive() && !e.isSpectator() && victims.test(e))) {
            e.hurt(Targeting.damage(Element.ARCANE, this, caster), damage);
        }
        entityData.set(ALIVE, wave.alive());
        Vec3 now = wave.at(wave.distance(), 0, 0);
        setPos(now.x, now.y, now.z);
        for (int i = 0; i < columns(); i++) {
            if (!isAlive(i)) continue;
            Vec3 low = wave.at(wave.distance(), ((i + 0.5) / columns() - 0.5) * SupremeArts.ANNIHILATION_WIDTH, -SupremeArts.ANNIHILATION_HEIGHT / 2 + 0.4);
            level.sendParticles(i % 3 == 0 ? ParticleTypes.FLAME : i % 3 == 1 ? ParticleTypes.END_ROD : ParticleTypes.SOUL_FIRE_FLAME, low.x, low.y, low.z, 1, 0.3, 0.2, 0.3, 0.02);
        }
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(COLUMNS, 1);
        entityData.define(ALIVE, 0);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public boolean isPickable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
