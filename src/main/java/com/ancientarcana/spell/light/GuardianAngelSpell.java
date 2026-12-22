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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;

/** Prevents one death while active; see CombatEvents for the rescue itself. */
public final class GuardianAngelSpell extends Spell {
    public GuardianAngelSpell() {
        super(define("guardian_angel", School.LIGHT, Element.LIGHT).mana(900, 600).cooldown(300).tree(1.5f, 2)
                .requires("divine_shield", "purification", "radiant_beam")
                .item(Items.TOTEM_OF_UNDYING, 1).item(Items.GHAST_TEAR, 4).item(Items.GOLDEN_APPLE, 4)
                .item(Items.GOLD_INGOT, 16).item(Items.GLOWSTONE_DUST, 16).item(Items.NETHER_STAR, 1)
                .param("duration_seconds", 120).param("regeneration_seconds", 20).param("regeneration_level", 2)
                .param("resistance_seconds", 10).param("resistance_level", 3));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        ServerPlayer caster = ctx.caster();
        caster.addEffect(new MobEffectInstance(ModEffects.GUARDIAN_ANGEL.get(), ctx.poweredTicks("duration_seconds"), 0, false, false, true));
        SpellFx.around(ctx.level(), ParticleTypes.END_ROD, caster, 80, 0.12);
        SpellFx.ring(ctx.level(), ParticleTypes.END_ROD, caster.position().add(0, 2.3, 0), 0.5, 24);
        SpellFx.sound(ctx.level(), caster.position(), SoundEvents.BEACON_ACTIVATE, 1.5f, 0.8f);
        return true;
    }

    /** Called when the protection prevents a death. */
    public void rescue(ServerPlayer player) {
        player.removeEffect(ModEffects.GUARDIAN_ANGEL.get());
        player.setHealth(2); // one heart
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, (int) (param("regeneration_seconds") * 20), (int) param("regeneration_level") - 1));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, (int) (param("resistance_seconds") * 20), (int) param("resistance_level") - 1));
        SpellFx.around(player.serverLevel(), ParticleTypes.TOTEM_OF_UNDYING, player, 80, 0.4);
        SpellFx.sound(player.serverLevel(), player.position(), SoundEvents.TOTEM_USE, 1, 1.2f);
    }
}
