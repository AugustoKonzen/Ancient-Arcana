package com.ancientarcana.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Total immobilisation; CombatEvents also cancels residual velocity and teleports. */
public final class FrozenEffect extends MobEffect {
    public FrozenEffect() {
        super(MobEffectCategory.HARMFUL, 0x9BE0FF);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, "6f1b1d0c-6d0b-4f3e-9f55-0f7a4f1a2c11", -1, AttributeModifier.Operation.MULTIPLY_TOTAL);
        addAttributeModifier(Attributes.FLYING_SPEED, "a2c9b8f4-3a1e-4d5b-8e0f-51c2d7e6b9a3", -1, AttributeModifier.Operation.MULTIPLY_TOTAL);
        addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, "0d7e5c3a-92b4-4c68-a1f7-3e8b6d2f4a90", 1, AttributeModifier.Operation.ADDITION);
    }
}
