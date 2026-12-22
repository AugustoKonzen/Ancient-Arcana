package com.ancientarcana.spell;

import net.minecraft.network.chat.Component;

public final class SpellMessages {
    private SpellMessages() {}

    public static Component noTarget() { return Component.translatable("message.ancientarcana.no_target"); }
    public static Component noGround() { return Component.translatable("message.ancientarcana.no_ground"); }
    public static Component noRoom() { return Component.translatable("message.ancientarcana.no_room"); }
    public static Component blocked() { return Component.translatable("message.ancientarcana.blocked"); }
}
