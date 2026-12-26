package com.ancientarcana.item.armor;

import com.ancientarcana.registry.ModAttributes;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.LivingEntity;

/** Piece of the Necromancer Armor, for Darkness. */
public final class NecromancerArmorItem extends AttunedArmorItem {
    public NecromancerArmorItem(Type type, Properties properties) { super(NecromancerArmorMaterial.INSTANCE, "necromancer", "darkness", () -> ModAttributes.DARKNESS_RESISTANCE.get(), ChatFormatting.LIGHT_PURPLE, type, properties); }

    public static boolean isWearing(LivingEntity entity, Type type) { return isWearing(entity, type, NecromancerArmorItem.class); }

    /** Whether Abyssal Attunement is active. */
    public static boolean isFullSet(LivingEntity entity) { return isFullSet(entity, NecromancerArmorItem.class); }
}
