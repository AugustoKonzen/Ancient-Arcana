package com.ancientarcana.effect;

import com.ancientarcana.registry.ModEffects;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Left by the light of the Fallen Archangel: each level weakens every kind of healing. Milk and Purification remove it. */
public final class CorruptionEffect extends MobEffect {
    public static final int DURATION = 500, MAX_LEVEL = 5;
    public static final double PER_LEVEL = 0.08;

    public CorruptionEffect() { super(MobEffectCategory.HARMFUL, 0xC9A227); }

    /** One more level, and the whole duration again. */
    public static void add(LivingEntity target, Entity source) {
        MobEffectInstance current = target.getEffect(ModEffects.CORRUPTION.get());
        int amplifier = current == null ? 0 : Math.min(MAX_LEVEL - 1, current.getAmplifier() + 1);
        target.addEffect(new MobEffectInstance(ModEffects.CORRUPTION.get(), DURATION, amplifier), source);
    }

    public static float healingMultiplier(int amplifier) { return (float) (1 - PER_LEVEL * Math.min(MAX_LEVEL, amplifier + 1)); }
}
