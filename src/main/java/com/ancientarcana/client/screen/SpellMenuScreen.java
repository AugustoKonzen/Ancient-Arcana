package com.ancientarcana.client.screen;

import com.ancientarcana.client.ClientSetup;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.network.Network;
import com.ancientarcana.network.QuickSlotPacket;
import com.ancientarcana.network.SelectSpellPacket;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Picks the active spell among the ones available to the player, and the ones that have a key of their own. */
public final class SpellMenuScreen extends Screen {
    private static final int CELL = 26, COLUMNS = 5, COLUMN_WIDTH = COLUMNS * CELL + 4, ROWS = 2;
    private record Slot(Spell spell, int x, int y) {}
    private final List<Slot> slots = new ArrayList<>();
    private static final int SECTION_HEIGHT = 16 + ROWS * CELL;
    private final List<School> schools = new ArrayList<>();
    private int startX, startY, columns, panelWidth, panelHeight;

    private static final int QUICK_HEIGHT = 26, NONE = -1;
    /** Of the first Quick Cast slot; the next ones follow to the right, or below it when the panel is at the side. */
    private int quickX, quickY, quickWidth;
    private boolean quickAtSide;
    /** Slot waiting for a spell. */
    private int armed = NONE;

    public SpellMenuScreen() {
        super(Component.translatable("screen.ancientarcana.spell_menu"));
    }

    @Override
    protected void init() {
        slots.clear();
        List<Spell> available = minecraft == null || minecraft.player == null ? List.of() : SpellEngine.available(minecraft.player);
        schools.clear();
        schools.addAll(School.TAUGHT);
        // The secret school only takes a place once the player has something in it.
        if (available.stream().anyMatch(s -> s.school() == School.UNORTHODOX)) schools.add(School.UNORTHODOX);
        // Three columns side by side when there is room; otherwise the schools are stacked, or paired if there are four.
        columns = width >= COLUMN_WIDTH * 3 + 20 ? 3 : schools.size() > 3 && width >= COLUMN_WIDTH * 2 + 20 ? 2 : 1;
        panelWidth = COLUMN_WIDTH * columns;
        panelHeight = SECTION_HEIGHT * ((schools.size() + columns - 1) / columns);
        // Stacked schools take the whole height, so the Quick Cast slots go beside them.
        quickAtSide = columns == 1;
        if (quickAtSide) {
            startX = (width - panelWidth * 2 - 20) / 2 + 8;
            startY = (height - panelHeight) / 2 + 6;
            quickX = startX + panelWidth + 20;
            quickY = startY;
            quickWidth = COLUMN_WIDTH;
        } else {
            startX = (width - panelWidth) / 2;
            startY = (height - panelHeight - QUICK_HEIGHT - 26) / 2 + 8;
            quickX = startX;
            quickY = startY + panelHeight + 26;
            quickWidth = panelWidth / PlayerMagic.QUICK_SLOTS;
        }
        for (int section = 0; section < schools.size(); section++) {
            School school = schools.get(section);
            int sx = sectionX(section), sy = sectionY(section) + 16;
            int i = 0;
            for (Spell spell : available) {
                if (spell.school() != school) continue;
                slots.add(new Slot(spell, sx + 3 + i % COLUMNS * CELL, sy + i / COLUMNS * CELL));
                i++;
            }
        }
    }

    /** Sections fill rows of columns; an incomplete last row is centred. */
    private int sectionX(int section) {
        int inRow = Math.min(columns, schools.size() - section / columns * columns);
        return startX + (columns - inRow) * COLUMN_WIDTH / 2 + section % columns * COLUMN_WIDTH;
    }

    private int quickX(int slot) { return quickAtSide ? quickX : quickX + slot * quickWidth; }
    private int quickY(int slot) { return quickAtSide ? quickY + slot * QUICK_HEIGHT : quickY; }
    /** @return the Quick Cast slot under the pointer, or NONE */
    private int quickAt(double x, double y) {
        for (int slot = 0; slot < PlayerMagic.QUICK_SLOTS; slot++) if (x >= quickX(slot) && x < quickX(slot) + quickWidth - 2 && y >= quickY(slot) && y < quickY(slot) + QUICK_HEIGHT - 2) return slot;
        return NONE;
    }
    private boolean onCross(int slot, double x, double y) { return x >= quickX(slot) + quickWidth - 13 && y < quickY(slot) + 12; }

    /** Icon, name and key of each slot, as the server last said they are. */
    private void renderQuick(GuiGraphics g, PlayerMagic magic, int mouseX, int mouseY) {
        int panel = quickAtSide ? panelWidth : quickWidth * PlayerMagic.QUICK_SLOTS;
        Ui.panel(g, quickX - 8, quickY - 17, panel + 16, QUICK_HEIGHT * (quickAtSide ? PlayerMagic.QUICK_SLOTS : 1) + 22);
        Component heading = armed == NONE ? Component.translatable("screen.ancientarcana.quick_cast") : Component.translatable("screen.ancientarcana.quick_cast.choose", armed + 1);
        g.drawCenteredString(font, heading, quickX + panel / 2, quickY - 11, armed == NONE ? 0xE7C7FF : 0xFFC94D);
        for (int slot = 0; slot < PlayerMagic.QUICK_SLOTS; slot++) {
            int x = quickX(slot), y = quickY(slot), right = x + quickWidth - 2;
            boolean hover = quickAt(mouseX, mouseY) == slot;
            Spell spell = magic.quick(slot);
            int border = armed == slot ? Ui.GOLD : hover ? 0xFFE0B8FF : spell == null ? Ui.LOCKED : Ui.PURPLE;
            g.fill(x, y, right, y + QUICK_HEIGHT - 2, border);
            g.fill(x + 1, y + 1, right - 1, y + QUICK_HEIGHT - 3, 0xFF1A1028);
            if (spell != null) g.blit(spell.icon(), x + 4, y + 4, 16, 16, 0, 0, 32, 32, 32, 32);
            KeyMapping key = ClientSetup.QUICK_CAST[slot];
            Component bound = key.isUnbound() ? Component.translatable("screen.ancientarcana.quick_cast.unbound") : Component.literal("[").append(key.getTranslatedKeyMessage()).append("]");
            int textX = x + 24, room = right - 3 - textX;
            fitted(g, spell == null ? Component.translatable("screen.ancientarcana.quick_cast.empty") : spell.displayName(), textX, y + 3, spell == null ? room : room - 9, spell == null ? 0x8A8092 : spell.school().color);
            fitted(g, bound, textX, y + 13, room, key.isUnbound() ? 0x8A8092 : 0xE8DCC0);
            if (spell != null) g.drawString(font, "×", right - 9, y + 3, hover && onCross(slot, mouseX, mouseY) ? 0xFF6060 : 0xB08A8A);
        }
    }

    private void fitted(GuiGraphics g, Component text, int x, int y, int room, int color) {
        String all = text.getString();
        g.drawString(font, font.width(all) <= room ? all : font.plainSubstrByWidth(all, room - font.width("…")) + "…", x, y, color);
    }

    private int sectionY(int section) { return startY + section / columns * SECTION_HEIGHT; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        if (minecraft == null || minecraft.player == null) return;
        PlayerMagic magic = MagicCapability.get(minecraft.player);
        Ui.panel(g, startX - 8, startY - 22, panelWidth + 16, panelHeight + 30);
        renderQuick(g, magic, mouseX, mouseY);
        g.drawCenteredString(font, title, startX + panelWidth / 2, startY - 15, 0xE7C7FF);
        for (int section = 0; section < schools.size(); section++) {
            School school = schools.get(section);
            g.drawCenteredString(font, school.displayName(), sectionX(section) + COLUMN_WIDTH / 2, sectionY(section) + 3, school.color);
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
        if (slots.isEmpty()) g.drawCenteredString(font, Component.translatable("screen.ancientarcana.no_spells"), startX + panelWidth / 2, startY + panelHeight / 2, 0xAAAAAA);
        int quick = quickAt(mouseX, mouseY);
        if (quick != NONE) {
            Spell bound = magic.quick(quick);
            List<net.minecraft.util.FormattedCharSequence> lines = new ArrayList<>();
            if (bound != null) lines.add(bound.displayName().withStyle(ChatFormatting.LIGHT_PURPLE).getVisualOrderText());
            String hint = armed == quick ? "cancel" : bound == null ? "assign" : "change";
            lines.addAll(font.split(Component.translatable("screen.ancientarcana.quick_cast." + hint).withStyle(ChatFormatting.GRAY), 180));
            g.renderTooltip(font, lines, mouseX, mouseY);
        }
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
            if (armed != NONE) {
                Network.toServer(new QuickSlotPacket(armed, slot.spell.id()));
                armed = NONE;
                Ui.click();
                return true;
            }
            Network.toServer(new SelectSpellPacket(slot.spell.id()));
            Ui.click();
            onClose();
            return true;
        }
        int quick = quickAt(x, y);
        if (quick != NONE && minecraft != null && minecraft.player != null) {
            boolean filled = MagicCapability.get(minecraft.player).quick(quick) != null;
            if (button == InputConstants.MOUSE_BUTTON_RIGHT || filled && onCross(quick, x, y)) {
                if (!filled) return true;
                Network.toServer(new QuickSlotPacket(quick, null));
                armed = NONE;
            } else armed = armed == quick ? NONE : quick;
            Ui.click();
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == InputConstants.KEY_ESCAPE && armed != NONE) {
            armed = NONE;
            return true;
        }
        if (ClientSetup.SPELL_MENU.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean isPauseScreen() { return false; }
}
