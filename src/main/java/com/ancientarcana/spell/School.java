package com.ancientarcana.spell;

import net.minecraft.network.chat.Component;

import java.util.Locale;

public enum School {
    ELEMENTAL(0xFFB05CFF), LIGHT(0xFFFFD966), DARKNESS(0xFF8E4BD8);

    public final int color;

    School(int color) {
        this.color = color;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component displayName() {
        return Component.translatable("school.ancientarcana." + key());
    }
}
