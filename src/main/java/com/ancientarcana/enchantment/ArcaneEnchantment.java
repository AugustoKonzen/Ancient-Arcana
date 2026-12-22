package com.ancientarcana.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/** Enchantment without direct behaviour; its bonus is read by MagicStats or Decapitation. */
public class ArcaneEnchantment extends Enchantment {
    private final int maxLevel;

    public ArcaneEnchantment(Rarity rarity, EnchantmentCategory category, EquipmentSlot[] slots, int maxLevel) {
        super(rarity, category, slots);
        this.maxLevel = maxLevel;
    }

    @Override public int getMaxLevel() { return maxLevel; }
    @Override public int getMinCost(int level) { return 5 + (level - 1) * (maxLevel > 3 ? 8 : 10); }
    @Override public int getMaxCost(int level) { return getMinCost(level) + 25; }
}
