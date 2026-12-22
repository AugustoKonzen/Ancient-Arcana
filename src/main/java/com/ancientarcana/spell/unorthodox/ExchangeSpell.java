package com.ancientarcana.spell.unorthodox;

import com.ancientarcana.magic.Displacement;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.spell.SpellContext;
import com.ancientarcana.spell.SpellMessages;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;

/** Swaps places with a creature; both keep their rotation and momentum. */
public final class ExchangeSpell extends UnorthodoxSpell {
    public ExchangeSpell() { super(define("exchange", 125, 12).param("range", 32)); }

    @Override
    protected boolean cast(SpellContext ctx, LivingEntity target) {
        if (!Displacement.swap(ctx.caster(), target)) return SpellEngine.fail(ctx.caster(), SpellMessages.noRoom());
        for (LivingEntity moved : new LivingEntity[]{ctx.caster(), target}) {
            SpellFx.around(ctx.level(), ParticleTypes.REVERSE_PORTAL, moved, 30, 0.1);
            SpellFx.sound(ctx.level(), moved.position(), SoundEvents.CHORUS_FRUIT_TELEPORT, 1, 1.2f);
        }
        return true;
    }
}
