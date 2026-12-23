package com.ancientarcana.spell.light;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.Items;

/** Heals the aimed living entity, or the caster. */
public final class HealingLightSpell extends Spell {
    public HealingLightSpell() {
        super(define("healing_light", School.LIGHT, Element.LIGHT).mana(150, 40).cooldown(5).tree(1, 0)
                .item(Items.GLISTERING_MELON_SLICE, 8).item(Items.GOLDEN_CARROT, 4).item(Items.GLOWSTONE_DUST, 4)
                .param("healing", 8).param("range", 16));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        LivingEntity target = Targeting.inSight(ctx.caster(), ctx.ranged("range"),
                e -> e.getMobType() != MobType.UNDEAD && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand));
        if (target == null) target = ctx.caster();
        else SpellFx.line(ctx.level(), ParticleTypes.END_ROD, ctx.eye().add(0, -0.3, 0), target.getBoundingBox().getCenter(), 0.5);
        target.heal(ctx.healing("healing"));
        SpellFx.around(ctx.level(), ParticleTypes.HEART, target, 6, 0);
        SpellFx.around(ctx.level(), ParticleTypes.END_ROD, target, 15, 0.03);
        SpellFx.sound(ctx.level(), target.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 1.3f);
        return true;
    }
}
