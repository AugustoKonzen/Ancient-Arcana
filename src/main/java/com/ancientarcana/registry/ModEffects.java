package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.effect.*;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, AncientArcana.MOD_ID);

    public static final RegistryObject<MobEffect> CURSE = EFFECTS.register("curse", CurseEffect::new);
    public static final RegistryObject<MobEffect> FROZEN = EFFECTS.register("frozen", FrozenEffect::new);
    public static final RegistryObject<MobEffect> SOUL_MARK = EFFECTS.register("soul_mark", () -> new SpellEffect(MobEffectCategory.HARMFUL, 0x4FD6D9));
    public static final RegistryObject<MobEffect> DIVINE_SHIELD = EFFECTS.register("divine_shield", () -> new SpellEffect(MobEffectCategory.BENEFICIAL, 0xFFE27A));
    public static final RegistryObject<MobEffect> GUARDIAN_ANGEL = EFFECTS.register("guardian_angel", () -> new SpellEffect(MobEffectCategory.BENEFICIAL, 0xFFF7D0));

    public static final RegistryObject<MobEffect> CHICKEN = EFFECTS.register("chicken", () -> new SpellEffect(MobEffectCategory.NEUTRAL, 0xF4F0E6));

    public static final RegistryObject<MobEffect> CORRUPTION = EFFECTS.register("corruption", CorruptionEffect::new);
    public static final RegistryObject<MobEffect> SOUL_FRAILTY = EFFECTS.register("soul_frailty", SoulFrailtyEffect::new);
    /** Given moment by moment by the area of the Dawncaller, so that it ends when leaving. */
    public static final RegistryObject<MobEffect> SANCTUARY = EFFECTS.register("sanctuary", () -> new SpellEffect(MobEffectCategory.BENEFICIAL, 0xFFE9A8));

    private ModEffects() {}
}
