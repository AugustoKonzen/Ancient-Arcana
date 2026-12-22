package com.ancientarcana.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Casting focus. Its multipliers live in the config and are applied by SpellContext. */
public final class AncientSpellGloveItem extends Item {
    public AncientSpellGloveItem(Properties properties) {
        super(properties);
    }

    // The glove has no durability, which vanilla would otherwise require for enchanting.
    @Override public boolean isEnchantable(ItemStack stack) { return true; }
    @Override public int getEnchantmentValue(ItemStack stack) { return 18; }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.ancientarcana.ancient_spell_glove.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
