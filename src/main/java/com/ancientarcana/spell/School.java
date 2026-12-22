package com.ancientarcana.spell;

import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

public enum School {
    ELEMENTAL(0xFFB05CFF), LIGHT(0xFFFFD966), DARKNESS(0xFF8E4BD8),
    /** Secret: only shown in creative or to players who know one of its spells, and never taught at the scriptorium. */
    UNORTHODOX(0xFFFF7AC8);

    /** The schools everyone knows about. */
    public static final List<School> TAUGHT = List.of(ELEMENTAL, LIGHT, DARKNESS);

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
