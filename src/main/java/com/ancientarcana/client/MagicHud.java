package com.ancientarcana.client;

import com.ancientarcana.magic.CastingFocus;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.MagicStats;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.spell.Spell;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** Mana bar, selected spell and Quick Cast slots, in the top left corner, clear of the hotbar and the chat. */
public final class MagicHud implements IGuiOverlay {
    private static final int BAR = 90, SLOT = 18, SLOTS_Y = 31;
    /** Where the next thing below may begin. */
    static final int BOTTOM = SLOTS_Y + SLOT + 9;

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        PlayerMagic magic = MagicCapability.get(mc.player);
        double max = MagicStats.maxMana(mc.player, magic);
        boolean creative = mc.player.getAbilities().instabuild;
        double mana = creative ? max : Math.min(magic.mana(), max);

        int x = 6, y = 6;
        Spell spell = magic.selected();
        g.fill(x, y, x + 22, y + 22, 0xFF6B4A1E);
        g.fill(x + 1, y + 1, x + 21, y + 21, 0xE0140C20);
        int textX = x + 26;
        if (spell != null) {
            g.blit(spell.icon(), x + 3, y + 3, 16, 16, 0, 0, 32, 32, 32, 32);
            if (!creative) cooldown(g, mc.font, magic, spell, x, y, 22, 1);
            g.drawString(mc.font, spell.displayName(), textX, y - 1, spell.school().color);
        }

        int barY = y + 10;
        g.fill(textX, barY, textX + BAR + 2, barY + 11, 0xFF6B4A1E);
        g.fill(textX + 1, barY + 1, textX + BAR + 1, barY + 10, 0xE0140C20);
        int filled = max <= 0 ? 0 : (int) (BAR * mana / max);
        g.fillGradient(textX + 1, barY + 1, textX + 1 + filled, barY + 10, 0xFF55C8FF, 0xFF2456C8);
        String text = creative ? "∞" : (int) mana + " / " + (int) max;
        g.drawCenteredString(mc.font, text, textX + 1 + BAR / 2, barY + 1, 0xFFFFFF);
        if (magic.shield() > 0) {
            String shield = "✦ " + Mth.ceil(magic.shield());
            g.drawString(mc.font, shield, textX + BAR + 6, barY + 1, 0xFFE27A);
        }
        if (magic.ward() > 0) g.drawString(mc.font, "❖ " + Mth.ceil(magic.ward()), textX + BAR + 6, magic.shield() > 0 ? barY + 12 : barY + 1, 0xD9A8FF);

        for (int slot = 0; slot < PlayerMagic.QUICK_SLOTS; slot++) quick(g, mc, magic, slot, x + slot * (SLOT + 3), mana, creative);
    }

    private static void quick(GuiGraphics g, Minecraft mc, PlayerMagic magic, int slot, int x, double mana, boolean creative) {
        Spell spell = magic.quick(slot);
        if (spell == null) {
            g.fill(x, SLOTS_Y, x + SLOT, SLOTS_Y + SLOT, 0x506B4A1E);
            g.fill(x + 1, SLOTS_Y + 1, x + SLOT - 1, SLOTS_Y + SLOT - 1, 0x60140C20);
        } else {
            // The same that the server asks for, except what depends on the target.
            boolean ready = CastingFocus.canCast(mc.player, spell) && !mc.player.isUsingItem() && (creative || mana >= spell.manaCost() * MagicStats.costMultiplier(mc.player));
            g.fill(x, SLOTS_Y, x + SLOT, SLOTS_Y + SLOT, ready ? 0xFF6B4A1E : 0xFF7A2230);
            g.fill(x + 1, SLOTS_Y + 1, x + SLOT - 1, SLOTS_Y + SLOT - 1, 0xE0140C20);
            g.blit(spell.icon(), x + 1, SLOTS_Y + 1, 16, 16, 0, 0, 32, 32, 32, 32);
            if (!ready) g.fill(x + 1, SLOTS_Y + 1, x + SLOT - 1, SLOTS_Y + SLOT - 1, 0xA0100818);
            if (!creative) cooldown(g, mc.font, magic, spell, x, SLOTS_Y, SLOT, 0.75f);
        }
        KeyMapping key = ClientSetup.QUICK_CAST[slot];
        String name = key.isUnbound() ? "-" : key.getTranslatedKeyMessage().getString();
        // Names such as "Left Shift" shrink, and lose the end if that is not enough.
        float scale = Mth.clamp((SLOT + 1f) / mc.font.width(name), 0.5f, 0.9f);
        label(g, mc.font, mc.font.plainSubstrByWidth(name, (int) ((SLOT + 2) / scale)), x + SLOT / 2f, SLOTS_Y + SLOT + 1, scale, spell == null ? 0x8A8092 : 0xE8DCC0);
    }

    /** Shade that goes down as the cooldown passes, with the time left. */
    private static void cooldown(GuiGraphics g, Font font, PlayerMagic magic, Spell spell, int x, int y, int size, float scale) {
        int cooldown = magic.cooldown(spell);
        if (cooldown <= 0) return;
        int total = Math.max(cooldown, (int) (spell.cooldownSeconds() * 20));
        int covered = Mth.ceil((size - 2f) * cooldown / total);
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(x + 1, y + size - 1 - covered, x + size - 1, y + size - 1, 0xB0000000);
        String left = cooldown >= 200 ? SpellEngine.formatSeconds(cooldown).replaceAll("\\.\\d+s$", "s") : SpellEngine.formatSeconds(cooldown);
        label(g, font, left, x + size / 2f, y + size / 2f - 4 * scale, scale, 0xFFFFFF);
        g.pose().popPose();
    }

    private static void label(GuiGraphics g, Font font, String text, float centerX, float y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(centerX, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, -font.width(text) / 2, 0, color);
        g.pose().popPose();
    }
}
