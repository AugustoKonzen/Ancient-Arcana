package com.ancientarcana.item.armor;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.registry.ModItems;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.crafting.Ingredient;

/** One step above netherite. */
final class ElementalArmorMaterial implements ArmorMaterial {
    static final ElementalArmorMaterial INSTANCE = new ElementalArmorMaterial();
    private static final double DURABILITY_OVER_NETHERITE = 1.2;

    private ElementalArmorMaterial() {}

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return (int) Math.round(ArmorMaterials.NETHERITE.getDurabilityForType(type) * DURABILITY_OVER_NETHERITE);
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return switch (type) {
            case HELMET, BOOTS -> 4;
            case CHESTPLATE -> 9;
            case LEGGINGS -> 7;
        };
    }

    @Override public int getEnchantmentValue() { return 15; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(ModItems.ELEMENTAL_ESSENCE.get()); }
    /** Also the prefix of the textures worn on the body. */
    @Override public String getName() { return AncientArcana.MOD_ID + ":elemental"; }
    @Override public float getToughness() { return 3; }
    @Override public float getKnockbackResistance() { return 0.1f; }
}
