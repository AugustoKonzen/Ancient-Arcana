package com.ancientarcana.spell.light;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Items;

/** Barrier that absorbs a limited amount of damage; see CombatEvents for the absorption itself. */
public final class DivineShieldSpell extends Spell {
    public DivineShieldSpell() {
        super(define("divine_shield", School.LIGHT, Element.LIGHT).mana(450, 100).cooldown(15).tree(3, 0)
                .item(Items.GOLD_INGOT, 16).item(Items.GLOWSTONE_DUST, 8).item(Items.AMETHYST_SHARD, 4).item(Items.SHIELD, 1)
                .param("absorption", 20).param("duration_seconds", 20));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        ServerPlayer caster = ctx.caster();
        ctx.magic().setShield(ctx.powered("absorption"));
        caster.removeEffect(ModEffects.DIVINE_SHIELD.get());
        caster.addEffect(new MobEffectInstance(ModEffects.DIVINE_SHIELD.get(), ctx.ticks("duration_seconds"), 0, false, false, true));
        for (double y = 0.2; y < 2.2; y += 0.5) SpellFx.ring(ctx.level(), ParticleTypes.END_ROD, caster.position().add(0, y, 0), 1.1, 16);
        SpellFx.sound(ctx.level(), caster.position(), SoundEvents.BEACON_ACTIVATE, 1, 1.4f);
        return true;
    }
}
