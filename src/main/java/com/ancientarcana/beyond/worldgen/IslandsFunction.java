package com.ancientarcana.beyond.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.Locale;

/** Gives {@link IslandTerrain} to the noise generator of the game. */
public final class IslandsFunction implements DensityFunction {
    public enum Output implements StringRepresentable {
        /** Ground or air. */
        DENSITY,
        /** Which biome, as the temperature of the biome source. */
        REGION,
        /** Where the ground is expected, for the surface rules. */
        SURFACE;

        static final Codec<Output> CODEC = StringRepresentable.fromEnum(Output::values);

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final Codec<IslandsFunction> CODEC = RecordCodecBuilder.create(i -> i.group(
            Output.CODEC.fieldOf("output").forGetter(f -> f.output),
            NoiseHolder.CODEC.fieldOf("shape").forGetter(f -> f.shape),
            NoiseHolder.CODEC.fieldOf("detail").forGetter(f -> f.detail),
            NoiseHolder.CODEC.fieldOf("caves").forGetter(f -> f.caves)).apply(i, IslandsFunction::new));
    private static final KeyDispatchDataCodec<IslandsFunction> KEY = KeyDispatchDataCodec.of(CODEC);

    private final Output output;
    private final NoiseHolder shape, detail, caves;
    private final IslandTerrain terrain;

    private IslandsFunction(Output output, NoiseHolder shape, NoiseHolder detail, NoiseHolder caves) {
        this.output = output;
        this.shape = shape;
        this.detail = detail;
        this.caves = caves;
        terrain = new IslandTerrain(shape::getValue, detail::getValue, caves::getValue);
    }

    @Override
    public double compute(FunctionContext at) {
        return switch (output) {
            case DENSITY -> terrain.density(at.blockX(), at.blockY(), at.blockZ());
            case REGION -> terrain.region(at.blockX(), at.blockZ());
            case SURFACE -> terrain.surface(at.blockX(), at.blockY(), at.blockZ());
        };
    }

    @Override public void fillArray(double[] values, ContextProvider provider) { provider.fillAllDirectly(values, this); }

    /** The first visitor brings the noises with the seed of the world; the following ones change nothing. */
    @Override
    public DensityFunction mapAll(Visitor visitor) {
        NoiseHolder a = visitor.visitNoise(shape), b = visitor.visitNoise(detail), c = visitor.visitNoise(caves);
        return visitor.apply(a.noise() == shape.noise() && b.noise() == detail.noise() && c.noise() == caves.noise() ? this : new IslandsFunction(output, a, b, c));
    }

    @Override public double minValue() { return -1; }
    @Override public double maxValue() { return 1; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return KEY; }
}
