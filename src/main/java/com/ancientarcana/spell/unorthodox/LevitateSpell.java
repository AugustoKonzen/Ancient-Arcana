package com.ancientarcana.spell.unorthodox;

import com.ancientarcana.magic.Displacement;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.spell.SpellContext;
import com.ancientarcana.spell.SpellMessages;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;

/** Channel that keeps pushing a creature upwards. Letting go is up to the caster. */
public final class LevitateSpell extends UnorthodoxSpell {
    public LevitateSpell() { super(define("levitate", 5, 5).channeled().param("range", 32).param("speed", 0.3)); }

    @Override
    public boolean startChannel(SpellContext ctx) {
        LivingEntity target = target(ctx);
        if (target == null) return SpellEngine.fail(ctx.caster(), SpellMessages.noTarget());
        ctx.magic().channel.targetId = target.getId();
        return true;
    }

    @Override
    public boolean channelTick(SpellContext ctx, int ticks, boolean pulse) {
        if (!(ctx.level().getEntity(ctx.magic().channel.targetId) instanceof LivingEntity target) || !target.isAlive()
                || !isTarget(ctx.caster(), target) || target.distanceTo(ctx.caster()) > ctx.ranged("range") + target.getBbWidth()) return false;
        Displacement.lift(target, ctx.powered("speed"));
        ctx.level().sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY(), target.getZ(), 1, target.getBbWidth() * 0.4, 0, target.getBbWidth() * 0.4, 0.02);
        if (ticks % 20 == 0) SpellFx.sound(ctx.level(), target.position(), SoundEvents.SHULKER_AMBIENT, 0.8f, 1.6f);
        return true;
    }
}
