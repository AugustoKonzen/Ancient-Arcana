package com.ancientarcana.spell.elemental;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Items;

/** Launches the caster where they look, even in mid-air, and protects from the following fall. */
public final class WindLeapSpell extends Spell {
    public WindLeapSpell() {
        super(define("wind_leap", School.ELEMENTAL, Element.WIND).mana(300, 40).cooldown(4).tree(0, 1).requires("wind_gust")
                .item(Items.FEATHER, 8).item(Items.PHANTOM_MEMBRANE, 2)
                .param("leap_speed", 1.6).param("fall_protection_seconds", 15));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        ServerPlayer caster = ctx.caster();
        caster.stopRiding();
        // ranged: for wind magic, bonuses increase the distance travelled
        caster.setDeltaMovement(ctx.look().scale(ctx.ranged("leap_speed")).add(0, 0.25, 0));
        caster.hurtMarked = true;
        caster.resetFallDistance();
        ctx.magic().fallGuard = ctx.ticks("fall_protection_seconds");
        ctx.magic().fallGuardAge = 0;
        SpellFx.around(ctx.level(), ParticleTypes.CLOUD, caster, 30, 0.12);
        SpellFx.sound(ctx.level(), caster.position(), SoundEvents.PHANTOM_FLAP, 1, 1.4f);
        return true;
    }
}
