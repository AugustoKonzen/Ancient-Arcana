package com.ancientarcana.magic;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.item.armor.ElementalArmorItem;
import com.ancientarcana.registry.ModEnchantments;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;

/** Derives final player statistics from natural progression and equipment. Works on both sides. */
public final class MagicStats {
    private MagicStats() {}

    private static double armorBonus(Player player, @Nullable RegistryObject<? extends Enchantment> enchantment) {
        if (enchantment == null) return 0;
        int levels = 0;
        for (ItemStack stack : player.getArmorSlots()) levels += stack.getEnchantmentLevel(enchantment.get());
        return levels == 0 ? 0 : levels * AAConfig.enchantPerLevel(enchantment.getId().getPath());
    }

    private static double pieceBonus(Player player, ArmorItem.Type type, String name) {
        return ElementalArmorItem.isWearing(player, type) ? AAConfig.armorValue(name) : 0;
    }

    /** Part of Elemental Attunement, the bonus of the full Elemental Armor. */
    private static double setBonus(Player player, String name) {
        return ElementalArmorItem.isFullSet(player) ? AAConfig.armorValue(name) : 0;
    }

    /** Natural maximum plus external bonuses; may exceed the natural cap. */
    public static double maxMana(Player player, PlayerMagic magic) {
        return magic.naturalMaxMana() + armorBonus(player, ModEnchantments.MAX_MANA) + pieceBonus(player, ArmorItem.Type.LEGGINGS, "leggings_max_mana");
    }

    public static double regenPerSecond(Player player, PlayerMagic magic) {
        double base = AAConfig.REGEN_FLAT.get() + maxMana(player, magic) * AAConfig.REGEN_PERCENT.get();
        return base * (1 + armorBonus(player, ModEnchantments.MANA_REGEN) + setBonus(player, "set_mana_regen"));
    }

    public static double powerMultiplier(Player player, Spell spell) {
        double bonus = armorBonus(player, ModEnchantments.powerFor(spell.element()));
        if (spell.school() == School.ELEMENTAL) {
            bonus += armorBonus(player, ModEnchantments.ELEMENTAL_POWER)
                    + pieceBonus(player, ArmorItem.Type.HELMET, "helmet_elemental_power") + setBonus(player, "set_elemental_power");
        }
        return 1 + bonus;
    }

    public static double costMultiplier(Player player) {
        int level = CastingFocus.glove(player).getEnchantmentLevel(ModEnchantments.ANCIENT_POWER.get());
        return Math.max(0, 1 - level * AAConfig.enchantPerLevel("ancient_power"));
    }

    public static int cooldownTicks(Player player, Spell spell) {
        double reduction = armorBonus(player, ModEnchantments.COOLDOWN_REDUCTION);
        // Recovery is a speed: 10% more of it makes a cooldown of 11 seconds last 10.
        double recovery = spell.school() == School.ELEMENTAL ? 1 + setBonus(player, "set_cooldown_recovery") : 1;
        return (int) Math.round(spell.cooldownSeconds() * 20 * Math.max(0, 1 - reduction) / recovery);
    }
}
