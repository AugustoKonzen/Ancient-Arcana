package com.ancientarcana.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/** Spell power enchantments are mutually exclusive on the same item. */
public final class PowerEnchantment extends ArcaneEnchantment {
    public PowerEnchantment(EquipmentSlot[] slots, int maxLevel) {
        super(Rarity.UNCOMMON, EnchantmentCategory.ARMOR, slots, maxLevel);
    }

    @Override
    protected boolean checkCompatibility(Enchantment other) {
        return !(other instanceof PowerEnchantment) && super.checkCompatibility(other);
    }
}
