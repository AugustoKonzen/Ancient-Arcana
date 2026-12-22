package com.ancientarcana.magic;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Purely cosmetic helpers, kept apart from the spell rules. */
public final class SpellFx {
    private SpellFx() {}

    public static void sound(ServerLevel level, Vec3 pos, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    public static void line(ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to, double step) {
        Vec3 delta = to.subtract(from);
        int count = (int) Math.min(300, delta.length() / step);
        for (int i = 0; i <= count; i++) {
            Vec3 p = from.add(delta.scale(count == 0 ? 0 : (double) i / count));
            level.sendParticles(particle, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    /** Jagged electric arc. */
    public static void arc(ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to) {
        int segments = Math.max(2, (int) (from.distanceTo(to) / 1.2));
        Vec3 previous = from;
        for (int i = 1; i <= segments; i++) {
            Vec3 next = from.lerp(to, (double) i / segments);
            if (i < segments) next = next.offsetRandom(level.random, 0.9f);
            line(level, particle, previous, next, 0.15);
            previous = next;
        }
    }

    /** Particles flying outwards in a cone. */
    public static void cone(ServerLevel level, ParticleOptions particle, Vec3 origin, Vec3 look, double spread, double speed, int count) {
        for (int i = 0; i < count; i++) {
            Vec3 v = look.offsetRandom(level.random, (float) spread * 2).normalize();
            Vec3 p = origin.add(v.scale(1.5));
            // count 0 makes the offset act as a velocity vector
            level.sendParticles(particle, p.x, p.y, p.z, 0, v.x, v.y, v.z, speed * (0.6 + level.random.nextDouble() * 0.4));
        }
    }

    public static void ring(ServerLevel level, ParticleOptions particle, Vec3 center, double radius, int count) {
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 * i / count;
            level.sendParticles(particle, center.x + Math.cos(a) * radius, center.y, center.z + Math.sin(a) * radius, 1, 0, 0.02, 0, 0);
        }
    }

    public static void around(ServerLevel level, ParticleOptions particle, Entity entity, int count, double speed) {
        level.sendParticles(particle, entity.getX(), entity.getY(0.5), entity.getZ(), count,
                entity.getBbWidth() * 0.6, entity.getBbHeight() * 0.35, entity.getBbWidth() * 0.6, speed);
    }
}
