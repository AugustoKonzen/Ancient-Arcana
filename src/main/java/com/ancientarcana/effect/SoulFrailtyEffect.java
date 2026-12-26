package com.ancientarcana.effect;

import com.ancientarcana.registry.ModEffects;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Left by the Ancient Lich: each level opens the soul a little more to darkness. Milk and Purification remove it. */
public final class SoulFrailtyEffect extends MobEffect {
    public static final int DURATION = 360, MAX_LEVEL = 3;
    public static final double PER_LEVEL = 0.08;

    public SoulFrailtyEffect() { super(MobEffectCategory.HARMFUL, 0x7A3FC4); }

    /** One more level, and the whole duration again. */
    public static void add(LivingEntity target, Entity source) {
        MobEffectInstance current = target.getEffect(ModEffects.SOUL_FRAILTY.get());
        int amplifier = current == null ? 0 : Math.min(MAX_LEVEL - 1, current.getAmplifier() + 1);
        target.addEffect(new MobEffectInstance(ModEffects.SOUL_FRAILTY.get(), DURATION, amplifier), source);
    }

    /** Only for damage of darkness. */
    public static float damageMultiplier(int amplifier) { return (float) (1 + PER_LEVEL * Math.min(MAX_LEVEL, amplifier + 1)); }
}
