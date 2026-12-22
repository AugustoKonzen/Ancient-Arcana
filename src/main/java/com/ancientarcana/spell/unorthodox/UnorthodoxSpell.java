package com.ancientarcana.spell.unorthodox;

import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import com.ancientarcana.spell.SpellMessages;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

/** Secret spells with no serious purpose. They are learned from an Ancient Unorthodox Thome, never at the scriptorium. */
public abstract class UnorthodoxSpell extends Spell {
    protected UnorthodoxSpell(Definition definition) { super(definition); }

    protected static Definition define(String path, double manaCost, double cooldown) {
        return define(path, School.UNORTHODOX, Element.CHAOS).mana(0, manaCost).cooldown(cooldown);
    }

    /** Any living creature, pets included; other players only where they may be attacked. */
    static boolean isTarget(ServerPlayer caster, LivingEntity entity) {
        // The dragon flies on rails and cannot be moved or disguised.
        return !(entity instanceof ArmorStand) && !(entity instanceof EnderDragon) && !caster.isPassengerOfSameVehicle(entity)
                && (!(entity instanceof Player other) || caster.canHarmPlayer(other));
    }

    @Nullable
    protected static LivingEntity target(SpellContext ctx) {
        return Targeting.inSight(ctx.caster(), ctx.ranged("range"), e -> isTarget(ctx.caster(), e));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        LivingEntity target = target(ctx);
        return target == null ? SpellEngine.fail(ctx.caster(), SpellMessages.noTarget()) : cast(ctx, target);
    }

    /** Effect of a spell aimed at a creature. */
    protected boolean cast(SpellContext ctx, LivingEntity target) { return false; }
}
