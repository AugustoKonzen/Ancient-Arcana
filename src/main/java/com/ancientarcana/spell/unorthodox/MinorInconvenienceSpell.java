package com.ancientarcana.spell.unorthodox;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Something happens to the target, or to the caster. What can happen is a secret: neither the grimoire nor any other
 * text of the game may tell. See {@link Inconvenience}.
 */
public final class MinorInconvenienceSpell extends UnorthodoxSpell {
    public MinorInconvenienceSpell() { super(define("minor_inconvenience", 75, 8).param("range", 24).param("backlash_chance", 0.2)); }

    @Override
    protected boolean cast(SpellContext ctx, LivingEntity target) {
        List<Inconvenience> drawn = new ArrayList<>(List.of(Inconvenience.values()));
        Collections.shuffle(drawn, new Random(ctx.level().random.nextLong()));
        LivingEntity victim = ctx.level().random.nextDouble() < ctx.param("backlash_chance") ? ctx.caster() : target;
        SpellFx.line(ctx.level(), ParticleTypes.WITCH, ctx.eye().add(0, -0.3, 0), target.getBoundingBox().getCenter(), 0.4);
        SpellFx.sound(ctx.level(), ctx.eye(), SoundEvents.EVOKER_CAST_SPELL, 0.8f, 1.5f);
        // The first one drawn is applied; the others only matter when it makes no sense for the victim, like
        // shuffling the hotbar of a cow.
        for (Inconvenience inconvenience : drawn) if (inconvenience.apply(ctx.caster(), victim)) return true;
        return false;
    }
}
