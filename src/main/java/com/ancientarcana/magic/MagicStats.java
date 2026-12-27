package com.ancientarcana.magic;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.item.armor.ArcaneArmorItem;
import com.ancientarcana.item.armor.ElementalArmorItem;
import com.ancientarcana.item.armor.NecromancerArmorItem;
import com.ancientarcana.item.armor.SeraphicArmorItem;
import com.ancientarcana.registry.ModEnchantments;
import com.ancientarcana.spell.Element;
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

    /** Part of Divine Attunement, the bonus of the full Seraphic Armor. */
    private static double divineBonus(Player player, String name) {
        return SeraphicArmorItem.isFullSet(player) ? AAConfig.armorValue(name) : 0;
    }

    /** Part of Abyssal Attunement, the bonus of the full Necromancer Armor. */
    private static double abyssalBonus(Player player, String name) {
        return NecromancerArmorItem.isFullSet(player) ? AAConfig.armorValue(name) : 0;
    }

    /** Natural maximum plus external bonuses; may exceed the natural cap. */
    public static double maxMana(Player player, PlayerMagic magic) {
        return magic.naturalMaxMana() + armorBonus(player, ModEnchantments.MAX_MANA) + pieceBonus(player, ArmorItem.Type.LEGGINGS, "leggings_max_mana")
                + (SeraphicArmorItem.isWearing(player, ArmorItem.Type.LEGGINGS) ? AAConfig.armorValue("seraphic_leggings_max_mana") : 0)
                + (NecromancerArmorItem.isWearing(player, ArmorItem.Type.LEGGINGS) ? AAConfig.armorValue("necromancer_leggings_max_mana") : 0) + ArcaneArmorItem.worn(player, ArcaneArmorItem.MANA);
    }

    public static double regenPerSecond(Player player, PlayerMagic magic) {
        double base = AAConfig.REGEN_FLAT.get() + maxMana(player, magic) * AAConfig.REGEN_PERCENT.get();
        return base * (1 + armorBonus(player, ModEnchantments.MANA_REGEN) + setBonus(player, "set_mana_regen") + divineBonus(player, "seraphic_set_mana_regen") + abyssalBonus(player, "necromancer_set_mana_regen")
                + ArcaneArmorItem.worn(player, ArcaneArmorItem.REGEN));
    }

    public static double powerMultiplier(Player player, Spell spell) { return powerMultiplier(player, spell.school(), spell.element()); }

    public static double powerMultiplier(Player player, School school, Element element) {
        double bonus = armorBonus(player, ModEnchantments.powerFor(element)) + attunedPower(player, school);
        if (school == School.ELEMENTAL) {
            bonus += armorBonus(player, ModEnchantments.ELEMENTAL_POWER)
                    + pieceBonus(player, ArmorItem.Type.HELMET, "helmet_elemental_power") + setBonus(player, "set_elemental_power");
        }
        return 1 + bonus;
    }

    /** Power of the Seraphic, the Necromancer and the arcane armors. It strengthens damage, healing and shields, but never makes an effect last longer or a curse deeper. */
    public static double attunedPower(Player player, School school) {
        return arcanePower(player, school) + switch (school) {
            case LIGHT -> (SeraphicArmorItem.isWearing(player, ArmorItem.Type.HELMET) ? AAConfig.armorValue("seraphic_helmet_light_power") : 0) + divineBonus(player, "seraphic_set_light_power");
            case DARKNESS -> (NecromancerArmorItem.isWearing(player, ArmorItem.Type.HELMET) ? AAConfig.armorValue("necromancer_helmet_darkness_power") : 0) + abyssalBonus(player, "necromancer_set_darkness_power");
            default -> 0;
        };
    }

    /** All Spell Power, that of the armors of the Arcane Beyond. It does not reach the unorthodox. */
    public static double arcanePower(Player player, School school) { return school == School.UNORTHODOX ? 0 : ArcaneArmorItem.worn(player, ArcaneArmorItem.POWER); }

    public static double costMultiplier(Player player) {
        int level = CastingFocus.glove(player).getEnchantmentLevel(ModEnchantments.ANCIENT_POWER.get());
        return Math.max(0, 1 - level * AAConfig.enchantPerLevel("ancient_power"));
    }

    public static int cooldownTicks(Player player, Spell spell) {
        double reduction = armorBonus(player, ModEnchantments.COOLDOWN_REDUCTION);
        // Recovery is a speed: 10% more of it makes a cooldown of 11 seconds last 10.
        double recovery = 1 + switch (spell.school()) {
            case ELEMENTAL -> setBonus(player, "set_cooldown_recovery");
            case LIGHT -> divineBonus(player, "seraphic_set_cooldown_recovery");
            case DARKNESS -> abyssalBonus(player, "necromancer_set_cooldown_recovery");
            default -> 0;
        };
        double left = 1 - Math.min(1, ArcaneArmorItem.worn(player, ArcaneArmorItem.COOLDOWN));
        int ticks = (int) Math.round(spell.cooldownSeconds() * 20 * Math.max(0, 1 - reduction) / recovery * left);
        return spell.cooldownSeconds() > 0 ? Math.max(1, ticks) : 0;
    }
}
