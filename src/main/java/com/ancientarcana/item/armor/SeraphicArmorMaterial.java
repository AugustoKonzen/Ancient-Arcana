package com.ancientarcana.item.armor;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.registry.ModItems;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

/** Protects exactly as much as the Elemental Armor. */
final class SeraphicArmorMaterial implements ArmorMaterial {
    static final SeraphicArmorMaterial INSTANCE = new SeraphicArmorMaterial();
    private static final ArmorMaterial EQUAL = ElementalArmorMaterial.INSTANCE;

    private SeraphicArmorMaterial() {}

    @Override public int getDurabilityForType(ArmorItem.Type type) { return EQUAL.getDurabilityForType(type); }
    @Override public int getDefenseForType(ArmorItem.Type type) { return EQUAL.getDefenseForType(type); }
    @Override public int getEnchantmentValue() { return EQUAL.getEnchantmentValue(); }
    @Override public SoundEvent getEquipSound() { return EQUAL.getEquipSound(); }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(ModItems.RADIANT_CRYSTAL.get()); }
    @Override public String getName() { return AncientArcana.MOD_ID + ":seraphic"; }
    @Override public float getToughness() { return EQUAL.getToughness(); }
    @Override public float getKnockbackResistance() { return EQUAL.getKnockbackResistance(); }
}
