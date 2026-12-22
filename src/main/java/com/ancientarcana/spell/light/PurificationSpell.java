package com.ancientarcana.spell.light;

import com.ancientarcana.magic.Hostility;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.Items;

import java.util.List;

/** Cleanses harmful effects; burns the undead instead. */
public final class PurificationSpell extends Spell {
    public PurificationSpell() {
        super(define("purification", School.LIGHT, Element.LIGHT).mana(300, 70).cooldown(10).tree(0, 1).requires("healing_light")
                .item(Items.MILK_BUCKET, 8).item(Items.GLOWSTONE_DUST, 8).item(Items.HONEY_BOTTLE, 4).item(Items.GOLDEN_APPLE, 1)
                .param("undead_damage", 14).param("range", 16));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        ServerPlayer caster = ctx.caster();
        LivingEntity target = Targeting.inSight(caster, ctx.ranged("range"),
                e -> e.getMobType() == MobType.UNDEAD ? Targeting.canHarm(caster, e) : !Hostility.isEnemyOf(e, caster));
        if (target == null) target = caster;
        else SpellFx.line(ctx.level(), ParticleTypes.END_ROD, ctx.eye().add(0, -0.3, 0), target.getBoundingBox().getCenter(), 0.4);

        if (target.getMobType() == MobType.UNDEAD) {
            Targeting.hurt(caster, element(), target, ctx.powered("undead_damage"));
            SpellFx.around(ctx.level(), ParticleTypes.FLASH, target, 1, 0);
        } else {
            for (MobEffectInstance effect : List.copyOf(target.getActiveEffects())) {
                if (effect.getEffect().getCategory() == MobEffectCategory.HARMFUL) target.removeEffect(effect.getEffect());
            }
            SpellFx.around(ctx.level(), ParticleTypes.HAPPY_VILLAGER, target, 20, 0);
        }
        SpellFx.around(ctx.level(), ParticleTypes.END_ROD, target, 25, 0.08);
        SpellFx.sound(ctx.level(), target.position(), SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.6f);
        return true;
    }
}
