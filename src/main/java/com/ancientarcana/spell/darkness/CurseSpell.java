package com.ancientarcana.spell.darkness;

import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import com.ancientarcana.spell.SpellMessages;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;

/** The target takes more damage from every source for a while. */
public final class CurseSpell extends Spell {
    public CurseSpell() {
        super(define("curse", School.DARKNESS, Element.DARKNESS).mana(200, 35).cooldown(5).tree(1, 0)
                .item(Items.SPIDER_EYE, 8).item(Items.ROTTEN_FLESH, 8).item(Items.FERMENTED_SPIDER_EYE, 4).item(Items.BONE, 1)
                .param("damage_bonus", 0.25).param("duration_seconds", 12).param("range", 24));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        LivingEntity target = Targeting.inSight(ctx.caster(), ctx.ranged("range"), e -> Targeting.canHarm(ctx.caster(), e));
        if (target == null) return SpellEngine.fail(ctx.caster(), SpellMessages.noTarget());
        int amplifier = com.ancientarcana.effect.CurseEffect.amplifierFor(ctx.powered("damage_bonus"));
        target.addEffect(new MobEffectInstance(ModEffects.CURSE.get(), ctx.ticks("duration_seconds"), amplifier), ctx.caster());
        if (target instanceof Mob mob) mob.setLastHurtByMob(ctx.caster());
        SpellFx.line(ctx.level(), ParticleTypes.WITCH, ctx.eye().add(0, -0.3, 0), target.getBoundingBox().getCenter(), 0.4);
        SpellFx.around(ctx.level(), ParticleTypes.SQUID_INK, target, 20, 0.02);
        SpellFx.sound(ctx.level(), target.position(), SoundEvents.ILLUSIONER_CAST_SPELL, 1, 0.6f);
        return true;
    }
}
