package com.ancientarcana.spell.unorthodox;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/** Makes a creature look like a chicken. Only its looks change; ChickenDisguise draws it. */
public final class ChickenmancySpell extends UnorthodoxSpell {
    public ChickenmancySpell() { super(define("chickenmancy", 150, 20).param("range", 24).param("duration_seconds", 20)); }

    @Override
    protected boolean cast(SpellContext ctx, LivingEntity target) {
        target.addEffect(new MobEffectInstance(ModEffects.CHICKEN.get(), ctx.poweredTicks("duration_seconds"), 0, false, false, true), ctx.caster());
        SpellFx.around(ctx.level(), ParticleTypes.POOF, target, 25, 0.05);
        SpellFx.sound(ctx.level(), target.position(), SoundEvents.CHICKEN_EGG, 1.5f, 0.8f);
        SpellFx.sound(ctx.level(), target.position(), SoundEvents.CHICKEN_AMBIENT, 1.5f, 1);
        return true;
    }
}
