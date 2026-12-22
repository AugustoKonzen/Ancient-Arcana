package com.ancientarcana.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.SimpleParticleType;

/** Self-lit, fading sprite particle. */
public final class ArcaneParticle extends TextureSheetParticle {
    private ArcaneParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
        super(level, x, y, z);
        xd = vx;
        yd = vy;
        zd = vz;
        friction = 0.98f;
        gravity = 0;
        hasPhysics = false;
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partialTick) { return 0xF000F0; }

    @Override
    public void tick() {
        super.tick();
        alpha = Math.max(0, 1 - (float) age / lifetime);
    }

    public record Glyph(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            ArcaneParticle p = new ArcaneParticle(level, x, y, z, vx, vy, vz);
            p.pickSprite(sprites);
            p.setColor(0.65f + level.random.nextFloat() * 0.3f, 0.35f, 1);
            p.quadSize = 0.05f + level.random.nextFloat() * 0.05f;
            p.setLifetime(25 + level.random.nextInt(25));
            return p;
        }
    }

    public record Beam(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            ArcaneParticle p = new ArcaneParticle(level, x, y, z, 0, 0, 0);
            p.pickSprite(sprites);
            p.setColor(1, 0.93f, 0.6f);
            p.quadSize = 0.14f;
            p.setLifetime(5);
            return p;
        }
    }
}
