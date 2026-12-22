package com.ancientarcana.spell.unorthodox;

import com.ancientarcana.magic.Displacement;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.spell.SpellContext;
import com.ancientarcana.spell.SpellMessages;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Sends a creature somewhere it can stand. Nothing else is promised. */
public final class RandomTeleportSpell extends UnorthodoxSpell {
    private static final int VERTICAL = 32;

    public RandomTeleportSpell() { super(define("random_teleport", 80, 10).param("range", 24).param("distance", 96)); }

    @Override
    protected boolean cast(SpellContext ctx, LivingEntity target) {
        Vec3 from = target.position();
        if (!Displacement.teleportRandomly(target, ctx.param("distance"), VERTICAL)) return SpellEngine.fail(ctx.caster(), SpellMessages.noRoom());
        ctx.level().sendParticles(ParticleTypes.PORTAL, from.x, from.y + 1, from.z, 50, 0.4, 0.6, 0.4, 0.5);
        SpellFx.sound(ctx.level(), from, SoundEvents.ENDERMAN_TELEPORT, 1, 1);
        SpellFx.around(ctx.level(), ParticleTypes.PORTAL, target, 50, 0.5);
        SpellFx.sound(ctx.level(), target.position(), SoundEvents.ENDERMAN_TELEPORT, 1, 1);
        return true;
    }
}
