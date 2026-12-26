package com.ancientarcana.item.armor;

import com.ancientarcana.registry.ModAttributes;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.LivingEntity;

/** Piece of the Seraphic Armor, for Light. */
public final class SeraphicArmorItem extends AttunedArmorItem {
    public SeraphicArmorItem(Type type, Properties properties) { super(SeraphicArmorMaterial.INSTANCE, "seraphic", "light", () -> ModAttributes.LIGHT_RESISTANCE.get(), ChatFormatting.YELLOW, type, properties); }

    public static boolean isWearing(LivingEntity entity, Type type) { return isWearing(entity, type, SeraphicArmorItem.class); }

    /** Whether Divine Attunement is active. */
    public static boolean isFullSet(LivingEntity entity) { return isFullSet(entity, SeraphicArmorItem.class); }
}
