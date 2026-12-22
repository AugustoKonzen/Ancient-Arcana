package com.ancientarcana.spell.elemental;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Continuous wind that pushes everything in front of the caster without hurting it. */
public final class WindGustSpell extends Spell {
    public WindGustSpell() {
        super(define("wind_gust", School.ELEMENTAL, Element.WIND).mana(100, 2).cooldown(1).channeled().tree(0, 0)
                .item(Items.FEATHER, 8).item(Items.SUGAR, 4).item(Items.PHANTOM_MEMBRANE, 1)
                .param("range", 9).param("cone_half_angle", 28).param("push_strength", 0.16));
    }

    @Override
    public boolean channelTick(SpellContext ctx, int ticks, boolean pulse) {
        ServerPlayer caster = ctx.caster();
        double range = ctx.ranged("range");
        Vec3 look = ctx.look();
        for (Entity target : Targeting.inCone(caster, Entity.class, range, ctx.param("cone_half_angle"),
                e -> e.isAlive() && !e.isSpectator() && !caster.isPassengerOfSameVehicle(e))) {
            // Never accelerate beyond a sane speed along the wind direction.
            if (target.getDeltaMovement().dot(look) > 1.5) continue;
            Targeting.push(target, look.scale(ctx.powered("push_strength")).add(0, 0.02, 0));
        }
        SpellFx.cone(ctx.level(), ParticleTypes.CLOUD, ctx.eye().add(0, -0.3, 0), look, 0.35, range / 10, 2);
        if (ticks % 10 == 0) SpellFx.sound(ctx.level(), caster.position(), SoundEvents.PHANTOM_FLAP, 0.8f, 0.6f);
        return true;
    }
}
