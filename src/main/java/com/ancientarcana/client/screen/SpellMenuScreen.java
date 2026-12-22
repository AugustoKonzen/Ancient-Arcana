package com.ancientarcana.client.screen;

import com.ancientarcana.client.ClientSetup;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.network.Network;
import com.ancientarcana.network.SelectSpellPacket;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Picks the active spell among the ones available to the player. */
public final class SpellMenuScreen extends Screen {
    private static final int CELL = 26, COLUMNS = 5, COLUMN_WIDTH = COLUMNS * CELL + 4, ROWS = 2;
    private record Slot(Spell spell, int x, int y) {}
    private final List<Slot> slots = new ArrayList<>();
    private int columnWidth, startX, startY, panelWidth, panelHeight;

    public SpellMenuScreen() {
        super(Component.translatable("screen.ancientarcana.spell_menu"));
    }

    @Override
    protected void init() {
        slots.clear();
        // Three columns side by side when there is room, otherwise stacked rows of schools.
        boolean wide = width >= COLUMN_WIDTH * 3 + 20;
        columnWidth = COLUMN_WIDTH;
        int sectionHeight = 16 + ROWS * CELL;
        panelWidth = wide ? COLUMN_WIDTH * 3 : COLUMN_WIDTH;
        panelHeight = wide ? sectionHeight : sectionHeight * 3;
        startX = (width - panelWidth) / 2;
        startY = (height - panelHeight) / 2 + 6;
        List<Spell> available = minecraft == null || minecraft.player == null ? List.of() : SpellEngine.available(minecraft.player);
        for (School school : School.values()) {
            int sx = startX + (wide ? school.ordinal() * COLUMN_WIDTH : 0);
            int sy = startY + 16 + (wide ? 0 : school.ordinal() * sectionHeight);
            int i = 0;
            for (Spell spell : available) {
                if (spell.school() != school) continue;
                slots.add(new Slot(spell, sx + 3 + i % COLUMNS * CELL, sy + i / COLUMNS * CELL));
                i++;
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        if (minecraft == null || minecraft.player == null) return;
        PlayerMagic magic = MagicCapability.get(minecraft.player);
        Ui.panel(g, startX - 8, startY - 22, panelWidth + 16, panelHeight + 30);
        g.drawCenteredString(font, title, width / 2, startY - 15, 0xE7C7FF);
        boolean wide = panelWidth > columnWidth;
        for (School school : School.values()) {
            int cx = startX + columnWidth / 2 + (wide ? school.ordinal() * columnWidth : 0);
            int cy = startY + 3 + (wide ? 0 : school.ordinal() * (16 + ROWS * CELL));
            g.drawCenteredString(font, school.displayName(), cx, cy, school.color);
        }
        Slot hovered = null;
        for (Slot slot : slots) {
            boolean hover = inside(slot, mouseX, mouseY);
            if (hover) hovered = slot;
            boolean selected = magic.selected() == slot.spell;
            Ui.node(g, slot.spell, slot.x, slot.y, selected ? Ui.GOLD : hover ? 0xFFE0B8FF : Ui.PURPLE, true);
            int cooldown = magic.cooldown(slot.spell);
            if (cooldown > 0 && !minecraft.player.getAbilities().instabuild) {
                g.fill(slot.x + 1, slot.y + 1, slot.x + 21, slot.y + 21, 0xA0000000);
                g.drawCenteredString(font, SpellEngine.formatSeconds(cooldown), slot.x + 11, slot.y + 7, 0xFFFFFF);
            }
        }
        if (slots.isEmpty()) g.drawCenteredString(font, Component.translatable("screen.ancientarcana.no_spells"), width / 2, startY + panelHeight / 2, 0xAAAAAA);
        if (hovered != null) {
            Spell s = hovered.spell;
            List<net.minecraft.util.FormattedCharSequence> lines = new ArrayList<>();
            lines.add(s.displayName().withStyle(ChatFormatting.LIGHT_PURPLE).getVisualOrderText());
            lines.addAll(font.split(s.description().withStyle(ChatFormatting.GRAY), 180));
            lines.add(Ui.costText(s).withStyle(ChatFormatting.AQUA).getVisualOrderText());
            lines.add(Component.translatable("screen.ancientarcana.cooldown", Ui.time(s.cooldownSeconds())).withStyle(ChatFormatting.GOLD).getVisualOrderText());
            g.renderTooltip(font, lines, mouseX, mouseY);
        }
    }

    private static boolean inside(Slot s, double x, double y) {
        return x >= s.x && x < s.x + 22 && y >= s.y && y < s.y + 22;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        for (Slot slot : slots) {
            if (!inside(slot, x, y)) continue;
            Network.toServer(new SelectSpellPacket(slot.spell.id()));
            Ui.click();
            onClose();
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (ClientSetup.SPELL_MENU.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean isPauseScreen() { return false; }
}
