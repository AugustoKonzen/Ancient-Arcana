package com.ancientarcana.magic;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.item.weapon.DawncallerItem;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** Rules about what the caster may hold. */
public final class CastingFocus {
    private CastingFocus() {}

    /** Spells need an empty main hand or the Ancient Spell Glove; those of Light can also use the Dawncaller. */
    public static boolean canCast(Player player) {
        ItemStack main = player.getMainHandItem();
        return player.isAlive() && !player.isSpectator() && (main.isEmpty() || main.is(ModItems.ANCIENT_SPELL_GLOVE.get()) || isStaffFor(player, MagicCapability.get(player).selected()));
    }

    private static boolean isStaffFor(Player player, @Nullable Spell spell) {
        return spell != null && spell.school() == School.LIGHT && player.getMainHandItem().getItem() instanceof DawncallerItem;
    }

    /** What the glove gives to every spell, the staff gives to those of Light. With the staff in hand the glove does nothing. */
    public static boolean hasFocus(Player player, Spell spell) { return hasGlove(player) || isStaffFor(player, spell); }

    public static double healingMultiplier(Player player, Spell spell) { return isStaffFor(player, spell) ? 1 + AAConfig.weaponValue("dawncaller_healing_bonus") : 1; }

    /** The glove used for casting: main hand, or off hand when the main hand is empty. */
    public static ItemStack glove(Player player) {
        ItemStack main = player.getMainHandItem();
        if (main.is(ModItems.ANCIENT_SPELL_GLOVE.get())) return main;
        ItemStack off = player.getOffhandItem();
        return main.isEmpty() && off.is(ModItems.ANCIENT_SPELL_GLOVE.get()) ? off : ItemStack.EMPTY;
    }

    public static boolean hasGlove(Player player) {
        return !glove(player).isEmpty();
    }
}
