package com.ancientarcana.spell.elemental;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;

/** Short cone of fire hitting many entities at once. */
public final class FlameWaveSpell extends Spell {
    public FlameWaveSpell() {
        super(define("flame_wave", School.ELEMENTAL, Element.FIRE).mana(350, 60).cooldown(5).tree(1, 1).requires("fireball")
                .item(Items.BLAZE_POWDER, 16).item(Items.MAGMA_CREAM, 8).item(Items.FIRE_CHARGE, 4).item(Items.LAVA_BUCKET, 1)
                .param("damage", 10).param("range", 8).param("cone_half_angle", 45).param("burn_seconds", 6));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        double range = ctx.ranged("range");
        for (LivingEntity target : Targeting.inCone(ctx.caster(), LivingEntity.class, range, ctx.param("cone_half_angle"),
                e -> Targeting.canHarm(ctx.caster(), e))) {
            Targeting.hurt(ctx.caster(), element(), target, ctx.powered("damage"));
            target.setSecondsOnFire((int) ctx.param("burn_seconds"));
        }
        SpellFx.cone(ctx.level(), ParticleTypes.FLAME, ctx.eye().add(0, -0.4, 0), ctx.look(), 0.8, range / 14, 160);
        SpellFx.cone(ctx.level(), ParticleTypes.LAVA, ctx.eye().add(0, -0.4, 0), ctx.look(), 0.8, range / 14, 20);
        SpellFx.sound(ctx.level(), ctx.eye(), SoundEvents.FIRECHARGE_USE, 1.2f, 0.7f);
        return true;
    }
}
