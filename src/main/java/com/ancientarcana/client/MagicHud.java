package com.ancientarcana.client;

import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.MagicStats;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.spell.Spell;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** Mana bar and selected spell, in the top left corner, clear of the hotbar and the chat. */
public final class MagicHud implements IGuiOverlay {
    private static final int BAR = 90;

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
            int cooldown = creative ? 0 : magic.cooldown(spell);
            if (cooldown > 0) {
                int total = Math.max(cooldown, (int) (spell.cooldownSeconds() * 20));
                int covered = Mth.ceil(20f * cooldown / total);
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(x + 1, y + 21 - covered, x + 21, y + 21, 0xB0000000);
                g.drawCenteredString(mc.font, cooldown >= 200 ? SpellEngine.formatSeconds(cooldown).replaceAll("\\.\\d+s$", "s") : SpellEngine.formatSeconds(cooldown), x + 11, y + 7, 0xFFFFFF);
                g.pose().popPose();
            }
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
    }
}
