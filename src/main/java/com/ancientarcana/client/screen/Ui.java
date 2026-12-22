package com.ancientarcana.client.screen;

import com.ancientarcana.spell.Spell;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;

/** Drawing and formatting helpers shared by the mod's screens. */
final class Ui {
    static final int GOLD = 0xFFFFC94D, PURPLE = 0xFF9A4DFF, LOCKED = 0xFF4A4152, GREEN = 0xFF7BE05A;

    private Ui() {}

    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF2A1A0C);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF9C6B2E);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xF0140C20);
    }

    /** 22x22 framed spell icon. */
    static void node(GuiGraphics g, Spell spell, int x, int y, int border, boolean bright) {
        g.fill(x, y, x + 22, y + 22, border);
        g.fill(x + 1, y + 1, x + 21, y + 21, 0xFF1A1028);
        g.blit(spell.icon(), x + 3, y + 3, 16, 16, 0, 0, 32, 32, 32, 32);
        if (!bright) g.fill(x + 1, y + 1, x + 21, y + 21, 0xA0100818);
    }

    static String number(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : String.format(java.util.Locale.ROOT, "%.2f", value).replaceAll("0+$", "");
    }

    static Component time(double seconds) {
        return seconds >= 60 && seconds % 60 == 0
                ? Component.translatable("screen.ancientarcana.minutes", number(seconds / 60))
                : Component.translatable("screen.ancientarcana." + (seconds == 1 ? "second" : "seconds"), number(seconds));
    }

    static MutableComponent costText(Spell spell) {
        String key = spell.isChanneled() ? "cost_channel" : spell.id().getPath().equals("raise_dead") ? "cost_each" : "cost";
        return Component.translatable("screen.ancientarcana." + key, number(spell.manaCost()),
                number(com.ancientarcana.config.AAConfig.CHANNEL_INTERVAL.get() / 20.0));
    }

    static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
    }
}
