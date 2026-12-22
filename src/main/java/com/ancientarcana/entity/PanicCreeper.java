package com.ancientarcana.entity;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A creeper that swells, makes a terrible noise and vanishes. It cannot hurt anything, nor drop anything. */
public final class PanicCreeper extends Creeper {
    /** A real creeper explodes on tick 30; this one must be gone before that. */
    private static final int FUSE = 28;
    /** Only one of the group makes the noise. */
    private boolean loud;

    public PanicCreeper(EntityType<? extends PanicCreeper> type, Level level) {
        super(type, level);
        setNoAi(true);
        setSwellDir(1);
    }

    public PanicCreeper(Level level, Vec3 pos, Vec3 facing, boolean loud) {
        this(ModEntities.PANIC_CREEPER.get(), level);
        this.loud = loud;
        Vec3 look = facing.subtract(pos);
        float yaw = (float) Math.toDegrees(Math.atan2(look.z, look.x)) - 90;
        moveTo(pos.x, pos.y, pos.z, yaw, 0);
        yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = yaw;
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel level && tickCount >= FUSE) {
            pretend(level);
            discard();
            return;
        }
        super.tick();
    }

    private void pretend(ServerLevel level) {
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(0.5), getZ(), 3, 0.5, 0.5, 0.5, 0);
        if (!loud) return;
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(0.5), getZ(), 1, 0, 0, 0, 0);
        // Many sounds at once are louder than one can be, and clip.
        for (float pitch : new float[]{0.5f, 0.55f, 0.65f, 0.8f, 1}) SpellFx.sound(level, position(), SoundEvents.GENERIC_EXPLODE, 10, pitch);
        SpellFx.sound(level, position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 10, 0.5f);
        SpellFx.sound(level, position(), SoundEvents.LIGHTNING_BOLT_THUNDER, 10, 0.6f);
        SpellFx.sound(level, position(), SoundEvents.WARDEN_SONIC_BOOM, 10, 0.5f);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) discard();
        return false;
    }

    /** Peaceful players panic too. */
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropExperience() { return false; }
}
