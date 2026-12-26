package com.ancientarcana.spell.darkness;

import com.ancientarcana.entity.AncientLich;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import com.ancientarcana.spell.SpellMessages;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;

/** Channeled link that moves health from the target to the caster. */
public final class LifeDrainSpell extends Spell {
    public LifeDrainSpell() {
        super(define("life_drain", School.DARKNESS, Element.DARKNESS).mana(350, 10).cooldown(4).channeled().tree(1, 1).requires("curse")
                .item(Items.FERMENTED_SPIDER_EYE, 8).item(Items.ROTTEN_FLESH, 8).item(Items.GHAST_TEAR, 4).item(Items.WITHER_ROSE, 1)
                .param("damage_per_pulse", 2).param("heal_fraction", 0.5).param("range", 12));
    }

    @Override
    public boolean startChannel(SpellContext ctx) {
        LivingEntity target = Targeting.inSight(ctx.caster(), ctx.ranged("range"), e -> Targeting.canHarm(ctx.caster(), e));
        if (target == null) return SpellEngine.fail(ctx.caster(), SpellMessages.noTarget());
        ctx.magic().channel.targetId = target.getId();
        return true;
    }

    @Override
    public boolean channelTick(SpellContext ctx, int ticks, boolean pulse) {
        ServerPlayer caster = ctx.caster();
        if (!(ctx.level().getEntity(ctx.magic().channel.targetId) instanceof LivingEntity target) || !Targeting.canHarm(caster, target)
                || target.distanceTo(caster) > ctx.ranged("range") + target.getBbWidth() || !caster.hasLineOfSight(target)) return false;
        if (pulse) {
            float before = target.getHealth();
            Targeting.hurt(caster, element(), target, ctx.powered("damage_per_pulse"));
            float drained = Math.max(0, before - target.getHealth());
            caster.heal(drained * (float) ctx.param("heal_fraction"));
            if (drained > 0 && target instanceof AncientLich lich) lich.crackWard();
        }
        if (ticks % 2 == 0) {
            SpellFx.line(ctx.level(), DustParticleOptions.REDSTONE, target.getBoundingBox().getCenter(), ctx.eye().add(0, -0.5, 0).add(ctx.look().scale(0.5)), 0.35);
        }
        if (ticks % 20 == 0) SpellFx.sound(ctx.level(), target.position(), SoundEvents.WARDEN_HEARTBEAT, 1.5f, 1.2f);
        return true;
    }
}
