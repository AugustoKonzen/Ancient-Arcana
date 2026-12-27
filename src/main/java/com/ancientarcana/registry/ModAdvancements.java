package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Advancements given by the code, whose only criterion nothing else can meet. */
public final class ModAdvancements {
    public static final ResourceLocation FIRST_ARCANIST = AncientArcana.id("arcane/first_arcanist");

    private ModAdvancements() {}

    public static void award(ServerPlayer player, ResourceLocation id) {
        Advancement advancement = player.server.getAdvancements().getAdvancement(id);
        if (advancement == null) return;
        for (String criterion : player.getAdvancements().getOrStartProgress(advancement).getRemainingCriteria()) player.getAdvancements().award(advancement, criterion);
    }

    public static boolean has(ServerPlayer player, ResourceLocation id) {
        Advancement advancement = player.server.getAdvancements().getAdvancement(id);
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }
}
