package com.ancientarcana.magic;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.item.weapon.ArcaneWeaponItem;
import com.ancientarcana.item.weapon.DawncallerItem;
import com.ancientarcana.item.weapon.LichStaffItem;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** Rules about what the caster may hold. */
public final class CastingFocus {
    private CastingFocus() {}

    /** Spells need an empty main hand, the Ancient Spell Glove or a weapon of the Arcane Beyond; those of Light can also use the Dawncaller, and those of Darkness the Staff of the Lich. */
    public static boolean canCast(Player player) { return canCast(player, MagicCapability.get(player).selected()); }

    /** The same for a spell that does not have to be the selected one. */
    public static boolean canCast(Player player, @Nullable Spell spell) {
        ItemStack main = player.getMainHandItem();
        return player.isAlive() && !player.isSpectator() && (main.isEmpty() || main.is(ModItems.ANCIENT_SPELL_GLOVE.get()) || main.getItem() instanceof ArcaneWeaponItem || isStaffFor(player, spell));
    }

    private static boolean isStaffFor(Player player, @Nullable Spell spell) {
        if (spell == null) return false;
        Item main = player.getMainHandItem().getItem();
        return spell.school() == School.LIGHT && main instanceof DawncallerItem || spell.school() == School.DARKNESS && main instanceof LichStaffItem;
    }

    /** What the glove gives to every spell, a staff gives to those of its school. With the staff in hand the glove does nothing. */
    public static boolean hasFocus(Player player, Spell spell) { return hasGlove(player) || isStaffFor(player, spell); }

    public static double healingMultiplier(Player player, Spell spell) { return isStaffFor(player, spell) && spell.school() == School.LIGHT ? 1 + AAConfig.weaponValue("dawncaller_healing_bonus") : 1; }

    /** Power that the staff itself adds to spells of Darkness, on top of being a focus, and that of the arcane weapons for every school, instead of being one. */
    public static double staffPower(Player player, Spell spell) {
        if (player.getMainHandItem().getItem() instanceof ArcaneWeaponItem weapon) return spell.school() == School.UNORTHODOX ? 0 : weapon.spellPower();
        return isStaffFor(player, spell) && spell.school() == School.DARKNESS ? AAConfig.weaponValue("lich_staff_darkness_power") : 0;
    }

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
