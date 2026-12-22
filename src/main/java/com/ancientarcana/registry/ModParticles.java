package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, AncientArcana.MOD_ID);

    /** Incomprehensible glyphs rising from an open grimoire. */
    public static final RegistryObject<SimpleParticleType> GLYPH = PARTICLES.register("glyph", () -> new SimpleParticleType(false));
    /** Short-lived light mote forming the Radiant Beam. */
    public static final RegistryObject<SimpleParticleType> BEAM = PARTICLES.register("beam", () -> new SimpleParticleType(false));

    private ModParticles() {}
}
