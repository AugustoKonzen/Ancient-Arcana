package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.beyond.worldgen.CrystalFeature;
import com.ancientarcana.beyond.worldgen.ExposedRootsFeature;
import com.ancientarcana.beyond.worldgen.FloatingRockFeature;
import com.ancientarcana.beyond.worldgen.IslandsFunction;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Code behind the worldgen files of The Arcane Beyond. */
public final class ModWorldgen {
    public static final DeferredRegister<Codec<? extends DensityFunction>> DENSITY = DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, AncientArcana.MOD_ID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, AncientArcana.MOD_ID);

    static {
        DENSITY.register("islands", () -> IslandsFunction.CODEC);
        FEATURES.register("crystals", CrystalFeature::new);
        FEATURES.register("floating_rock", FloatingRockFeature::new);
        FEATURES.register("exposed_roots", ExposedRootsFeature::new);
    }

    private ModWorldgen() {}
}
