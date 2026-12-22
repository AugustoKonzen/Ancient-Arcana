package com.ancientarcana.spell.unorthodox;

import com.ancientarcana.magic.Displacement;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;

/** Throws a creature where the caster is looking. The spell itself never hurts; landing might. Also its greater form. */
public final class YeetSpell extends UnorthodoxSpell {
    private final boolean greater;

    private YeetSpell(Definition definition, boolean greater) {
        super(definition);
        this.greater = greater;
    }

    public static YeetSpell normal() { return new YeetSpell(define("yeet", 100, 5).param("range", 20).param("strength", 3.5), false); }
    public static YeetSpell greater() { return new YeetSpell(define("greater_yeet", 1000, 300).param("range", 24).param("strength", 40), true); }

    @Override
    protected boolean cast(SpellContext ctx, LivingEntity target) {
        // A little extra height keeps a level throw from scraping the ground.
        Displacement.launch(target, ctx.look().scale(ctx.powered("strength")).add(0, greater ? 1 : 0.35, 0));
        SpellFx.around(ctx.level(), ParticleTypes.CLOUD, target, 20, 0.15);
        SpellFx.sound(ctx.level(), target.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
        if (greater) {
            SpellFx.around(ctx.level(), ParticleTypes.EXPLOSION_EMITTER, target, 1, 0);
            SpellFx.sound(ctx.level(), target.position(), SoundEvents.WARDEN_SONIC_BOOM, 3, 0.8f);
            SpellFx.sound(ctx.level(), target.position(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 3, 0.5f);
        }
        return true;
    }
}
