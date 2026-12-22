package com.ancientarcana.spell.light;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModParticles;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Continuous piercing beam, stronger against the undead. */
public final class RadiantBeamSpell extends Spell {
    public RadiantBeamSpell() {
        super(define("radiant_beam", School.LIGHT, Element.LIGHT).mana(600, 8).cooldown(3).channeled().tree(2, 1).requires("healing_light")
                .item(Items.GLOWSTONE_DUST, 16).item(Items.GOLD_INGOT, 8).item(Items.GHAST_TEAR, 4).item(Items.BEACON, 1)
                .param("damage_per_pulse", 3).param("undead_multiplier", 1.5).param("range", 24).param("beam_radius", 0.4));
    }

    @Override
    public boolean channelTick(SpellContext ctx, int ticks, boolean pulse) {
        ServerPlayer caster = ctx.caster();
        Vec3 end = Targeting.sightEnd(caster, ctx.ranged("range"));
        if (pulse) {
            for (LivingEntity target : Targeting.alongLine(ctx.level(), ctx.eye(), end, ctx.param("beam_radius"), e -> Targeting.canHarm(caster, e))) {
                float damage = ctx.powered("damage_per_pulse");
                if (target.getMobType() == MobType.UNDEAD) damage *= (float) ctx.param("undead_multiplier");
                Targeting.hurt(caster, element(), target, damage);
            }
        }
        if (ticks % 2 == 0) {
            Vec3 start = ctx.eye().add(0, -0.35, 0).add(ctx.look().scale(0.8));
            SpellFx.line(ctx.level(), ModParticles.BEAM.get(), start, end, 0.25);
            ctx.level().sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 2, 0.1, 0.1, 0.1, 0.05);
        }
        if (ticks % 20 == 0) SpellFx.sound(ctx.level(), caster.position(), SoundEvents.BEACON_AMBIENT, 1.5f, 1.8f);
        return true;
    }
}
