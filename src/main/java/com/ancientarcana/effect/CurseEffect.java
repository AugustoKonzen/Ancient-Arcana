package com.ancientarcana.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Increases all damage taken. The amplifier stores the bonus in steps of 5%. */
public final class CurseEffect extends MobEffect {
    private static final float STEP = 0.05f;

    public CurseEffect() {
        super(MobEffectCategory.HARMFUL, 0x5B1A78);
    }

    public static int amplifierFor(float bonus) {
        return Math.min(127, Math.max(0, Math.round(bonus / STEP) - 1));
    }

    public static float damageMultiplier(int amplifier) {
        return 1 + (amplifier + 1) * STEP;
    }
}
