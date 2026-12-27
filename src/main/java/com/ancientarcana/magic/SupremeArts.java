package com.ancientarcana.magic;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.entity.AnnihilationWave;
import com.ancientarcana.entity.SpellVisual;
import com.ancientarcana.spell.Element;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

/** The two abilities of the Godslayer, the same whoever holds it. When they are used, against whom and at what cost is up to each one. */
public final class SupremeArts {
    public static final double ANNIHILATION_RANGE = 50, ANNIHILATION_WIDTH = 10, ANNIHILATION_HEIGHT = 5, JUDGEMENT_RADIUS = 30, JUDGEMENT_HEIGHT = 8;
    /** The axis of the wave over the feet of whoever releases it, so that its lower part runs along the ground. */
    public static final double AXIS = 2.3;
    private static final float STEEPEST = 35;
    /** The colors of the three schools and of what they make together. */
    private static final ParticleOptions[] SCHOOLS = {ParticleTypes.FLAME, ParticleTypes.END_ROD, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.WITCH};

    private SupremeArts() {}

    // ------------------------------------------------------------------ Annihilation

    public static double annihilationDamage() { return AAConfig.weaponValue("annihilation_damage"); }

    /** One moment of its preparation, from 0 to 1: the three schools converge on the raised blade. */
    public static void gather(ServerLevel level, LivingEntity caster, int tick, double progress) {
        Vec3 blade = caster.position().add(0, caster.getBbHeight() + 1.2, 0);
        double radius = 4.5 * (1 - progress) + 0.4;
        for (int i = 0; i < SCHOOLS.length; i++) {
            double angle = Math.PI * 2 * i / SCHOOLS.length + tick * 0.28;
            level.sendParticles(SCHOOLS[i], blade.x + Math.cos(angle) * radius, blade.y + Math.sin(tick * 0.2 + i) * 0.6, blade.z + Math.sin(angle) * radius, 1, 0.05, 0.05, 0.05, 0);
        }
        if (tick % 3 == 0) level.sendParticles(ParticleTypes.ENCHANTED_HIT, blade.x, blade.y, blade.z, 2 + (int) (progress * 8), 0.15, 0.6, 0.15, 0.05);
        if (tick % 10 == 1) SpellFx.sound(level, blade, SoundEvents.BEACON_AMBIENT, 2, (float) (0.6 + progress));
    }

    public static float limitPitch(float pitch) { return Mth.clamp(pitch, -STEEPEST, STEEPEST); }

    /** The strip of ground it will run over, from the moment its direction is decided. */
    public static SpellVisual mark(ServerLevel level, LivingEntity caster, float yaw, int ticks) {
        SpellVisual mark = SpellVisual.lane(level, caster.position(), yaw, ticks, (float) ANNIHILATION_WIDTH, (float) ANNIHILATION_RANGE);
        level.addFreshEntity(mark);
        SpellFx.sound(level, caster.position(), SoundEvents.TRIDENT_THUNDER, 3, 1.6f);
        SpellFx.sound(level, caster.position(), SoundEvents.BELL_BLOCK, 3, 0.5f);
        return mark;
    }

    public static AnnihilationWave annihilate(ServerLevel level, LivingEntity caster, float yaw, float pitch, float damage, Predicate<LivingEntity> victims) {
        AnnihilationWave wave = new AnnihilationWave(level, caster, caster.position().add(0, AXIS, 0), yaw, limitPitch(pitch), damage, victims);
        level.addFreshEntity(wave);
        SpellFx.sound(level, caster.position(), SoundEvents.WARDEN_SONIC_BOOM, 3, 0.7f);
        SpellFx.sound(level, caster.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.4f);
        return wave;
    }

    // ------------------------------------------------------------------ Arcane Judgement

    public static double judgementDamage() { return AAConfig.weaponValue("arcane_judgement_damage"); }

    /** Three circles that close in, the limit of what it will reach, and the sword in the ground. */
    public static SpellVisual[] circles(ServerLevel level, Vec3 center, float yaw, int ticks) {
        SpellVisual[] visuals = {SpellVisual.judgement(level, center, ticks, (float) JUDGEMENT_RADIUS * 2), SpellVisual.sword(level, center.add(Vec3.directionFromRotation(0, yaw).scale(1.1)), yaw, ticks + 10)};
        for (SpellVisual visual : visuals) level.addFreshEntity(visual);
        SpellFx.sound(level, center, SoundEvents.ANVIL_LAND, 2, 0.5f);
        SpellFx.sound(level, center, SoundEvents.WARDEN_SONIC_CHARGE, 3, 0.5f);
        return visuals;
    }

    public static void converge(ServerLevel level, Vec3 center, int tick, double progress) {
        for (int i = 0; i < 12; i++) {
            double angle = Math.PI * 2 * i / 12 + tick * 0.05, radius = JUDGEMENT_RADIUS * (1 - progress) * (0.4 + 0.3 * (i % 3));
            level.sendParticles(SCHOOLS[i % SCHOOLS.length], center.x + Math.cos(angle) * radius, center.y + 0.4 + progress * 2, center.z + Math.sin(angle) * radius, 1, 0, 0.1, 0, 0);
        }
        // Where it ends
        if (tick % 10 == 0) SpellFx.ring(level, ParticleTypes.END_ROD, center.add(0, 0.5, 0), JUDGEMENT_RADIUS, 90);
        if (tick % 20 == 0) SpellFx.sound(level, center, SoundEvents.WARDEN_HEARTBEAT, 3, (float) (0.5 + progress * 0.8));
    }

    /** One pulse, stopped by whole blocks. */
    public static void judge(ServerLevel level, LivingEntity caster, Vec3 center, float damage, Predicate<LivingEntity> victims) {
        Vec3 heart = center.add(0, 1.2, 0);
        AABB area = new AABB(center, center).inflate(JUDGEMENT_RADIUS, JUDGEMENT_HEIGHT, JUDGEMENT_RADIUS);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != caster && victims.test(e))) {
            if (e.position().subtract(center).horizontalDistance() > JUDGEMENT_RADIUS || Math.abs(e.getY() - center.y) > JUDGEMENT_HEIGHT || EnergyWave.Cover.hides(level, heart, e)) continue;
            e.hurt(Targeting.damage(Element.ARCANE, caster, caster), damage);
        }
        level.addFreshEntity(SpellVisual.pulse(level, center, 14, (float) JUDGEMENT_RADIUS * 2));
        for (int r = 2; r <= JUDGEMENT_RADIUS; r += 4) SpellFx.ring(level, SCHOOLS[r / 4 % SCHOOLS.length], center.add(0, 0.6, 0), r, r * 3);
        SpellFx.sound(level, center, SoundEvents.WARDEN_SONIC_BOOM, 4, 0.5f);
        SpellFx.sound(level, center, SoundEvents.GENERIC_EXPLODE, 3, 0.5f);
    }
}
