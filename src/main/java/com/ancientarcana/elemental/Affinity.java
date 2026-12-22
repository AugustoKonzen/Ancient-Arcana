package com.ancientarcana.elemental;

import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The five affinities of the elemental school, shared by the blocks, creatures, materials and weapons of its temple. */
public enum Affinity implements StringRepresentable {
    FIRE("fire", "fire", "fire", Element.FIRE, 0xFF7A2A, ParticleTypes.FLAME, BossEvent.BossBarColor.RED),
    ICE("ice", "frost", "frozen", Element.ICE, 0x7FD8FF, ParticleTypes.SNOWFLAKE, BossEvent.BossBarColor.BLUE),
    AIR("air", "wind", "wind", Element.WIND, 0xE4F4EE, ParticleTypes.CLOUD, BossEvent.BossBarColor.WHITE),
    EARTH("earth", "earth", "earthen", Element.EARTH, 0x8FC05A, new DustParticleOptions(new Vector3f(0.55f, 0.45f, 0.25f), 1.2f), BossEvent.BossBarColor.GREEN),
    LIGHTNING("lightning", "storm", "storm", Element.LIGHTNING, 0xC79BFF, ParticleTypes.ELECTRIC_SPARK, BossEvent.BossBarColor.YELLOW);

    private final String name;
    /** Prefixes of the registry names of the wisp and of the essence. */
    public final String wisp, essence;
    public final Element element;
    public final int color;
    public final ParticleOptions particle;
    public final BossEvent.BossBarColor bar;

    Affinity(String name, String wisp, String essence, Element element, int color, ParticleOptions particle, BossEvent.BossBarColor bar) {
        this.name = name;
        this.wisp = wisp;
        this.essence = essence;
        this.element = element;
        this.color = color;
        this.particle = particle;
        this.bar = bar;
    }

    @Override public String getSerializedName() { return name; }

    public static Affinity byIndex(int index) { return values()[Math.floorMod(index, values().length)]; }

    /** What a hit of this affinity does besides damage. */
    public void afflict(LivingEntity target, Entity from, int seconds) {
        switch (this) {
            case FIRE -> target.setSecondsOnFire(seconds);
            case ICE -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, seconds * 20, 1), from);
            case AIR -> push(target, from, 1.3, 0.45);
            case EARTH -> push(target, from, 0.5, 0.2);
            case LIGHTNING -> {} // simply hits harder
        }
    }

    /** Throws the target away from a point of origin, as far as its knockback resistance allows. */
    public static void push(LivingEntity target, Entity from, double strength, double up) {
        double factor = 1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        if (factor <= 0) return;
        Vec3 away = target.position().subtract(from.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : away.normalize().scale(strength * factor);
        Targeting.push(target, away.add(0, up * factor, 0));
    }
}
