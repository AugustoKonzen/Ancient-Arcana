package com.ancientarcana.magic;

import com.ancientarcana.registry.ModItems;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Rules about what the caster may hold. */
public final class CastingFocus {
    private CastingFocus() {}

    /** Spells need an empty main hand or the Ancient Spell Glove. */
    public static boolean canCast(Player player) {
        ItemStack main = player.getMainHandItem();
        return player.isAlive() && !player.isSpectator() && (main.isEmpty() || main.is(ModItems.ANCIENT_SPELL_GLOVE.get()));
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
