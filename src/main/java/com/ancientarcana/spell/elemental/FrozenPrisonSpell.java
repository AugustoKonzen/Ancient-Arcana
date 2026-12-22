package com.ancientarcana.spell.elemental;

import com.ancientarcana.entity.SpellVisual;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.registry.ModTags;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import com.ancientarcana.spell.SpellMessages;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;

/** Encases one entity in ice; bosses are only slowed. */
public final class FrozenPrisonSpell extends Spell {
    public FrozenPrisonSpell() {
        super(define("frozen_prison", School.ELEMENTAL, Element.ICE).mana(400, 70).cooldown(10).tree(2, 1).requires("frostbolt")
                .item(Items.PACKED_ICE, 16).item(Items.BLUE_ICE, 8).item(Items.SNOW_BLOCK, 4)
                .param("range", 20).param("duration_seconds", 4).param("boss_slow_level", 4));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        LivingEntity target = Targeting.inSight(ctx.caster(), ctx.ranged("range"), e -> Targeting.canHarm(ctx.caster(), e));
        if (target == null) return SpellEngine.fail(ctx.caster(), SpellMessages.noTarget());
        int duration = ctx.poweredTicks("duration_seconds");
        if (target.getType().is(ModTags.BOSSES)) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, (int) ctx.param("boss_slow_level") - 1), ctx.caster());
        } else {
            target.addEffect(new MobEffectInstance(ModEffects.FROZEN.get(), duration, 0, false, false, true), ctx.caster());
            ctx.level().addFreshEntity(SpellVisual.ice(ctx.level(), target, duration));
        }
        if (target instanceof Mob mob) mob.setLastHurtByMob(ctx.caster());
        SpellFx.line(ctx.level(), ParticleTypes.SNOWFLAKE, ctx.eye().add(0, -0.3, 0), target.getBoundingBox().getCenter(), 0.3);
        SpellFx.around(ctx.level(), ParticleTypes.SNOWFLAKE, target, 40, 0.05);
        SpellFx.sound(ctx.level(), target.position(), SoundEvents.PLAYER_HURT_FREEZE, 1, 0.7f);
        return true;
    }
}
