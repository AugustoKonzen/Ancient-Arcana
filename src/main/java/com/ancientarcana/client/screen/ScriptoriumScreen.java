package com.ancientarcana.client.screen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.ScriptoriumBlock;
import com.ancientarcana.magic.*;
import com.ancientarcana.network.LearnSpellPacket;
import com.ancientarcana.network.Network;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.Spells;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Spell progression: details on the left, skill tree in the middle, requirements on the right. */
public final class ScriptoriumScreen extends Screen {
    private static final ResourceLocation BACKGROUND = AncientArcana.id("textures/gui/scriptorium.png");
    private static final int W = 400, H = 232;
    private static final int LEFT_X = 10, LEFT_W = 112, MID_X = 131, MID_W = 150, RIGHT_X = 291, RIGHT_W = 99;
    private static final int TOP_Y = 30, TREE_Y = 62;
    private static final int TEXT = 0xE8E0F0, DIM = 0x9A8FA8, TITLE = 0xC89BFF, BAD = 0xFF6B6B;

    private final BlockPos pos;
    private School school = School.ELEMENTAL;
    private Spell selected = Spells.ofSchool(School.ELEMENTAL).get(0);
    private int left, top;

    public ScriptoriumScreen(BlockPos pos) {
        super(Component.translatable("block.ancientarcana.ancient_scriptorium"));
        this.pos = pos;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(0, (height - H) / 2);
    }

    /** Closes when the grimoire is taken away, the table breaks or the player leaves. */
    @Override
    public void tick() {
        LocalPlayer player = minecraft == null ? null : minecraft.player;
        if (player == null) return;
        BlockState state = player.level().getBlockState(pos);
        boolean usable = state.is(ModBlocks.ANCIENT_SCRIPTORIUM.get()) && state.getValue(ScriptoriumBlock.HAS_GRIMOIRE);
        if (!usable || !player.isAlive() || player.distanceToSqr(pos.getCenter()) > 64) onClose();
    }

    // ------------------------------------------------------------------ rendering

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        if (minecraft == null || minecraft.player == null) return;
        LocalPlayer player = minecraft.player;
        PlayerMagic magic = MagicCapability.get(player);
        g.blit(BACKGROUND, left, top, W, H, 0, 0, W, H, 512, 256);
        g.drawCenteredString(font, title, left + W / 2, top + 9, 0xE7C7FF);
        renderTabs(g, mouseX, mouseY);
        Spell hoveredNode = renderTree(g, magic, mouseX, mouseY);
        ItemStack hoveredItem = renderDetails(g, player, magic, mouseX, mouseY);
        renderStatus(g, player, magic);
        if (hoveredNode != null) g.renderTooltip(font, hoveredNode.displayName(), mouseX, mouseY);
        else if (!hoveredItem.isEmpty()) g.renderTooltip(font, hoveredItem, mouseX, mouseY);
    }

    private int tabX(School s) { return left + MID_X + s.ordinal() * (MID_W / 3); }

    private void renderTabs(GuiGraphics g, int mouseX, int mouseY) {
        int w = MID_W / 3 - 2;
        for (School s : School.values()) {
            int x = tabX(s), y = top + TOP_Y;
            boolean active = s == school;
            g.fill(x, y, x + w, y + 18, active ? Ui.GOLD : 0xFF5A3F78);
            g.fillGradient(x + 1, y + 1, x + w - 1, y + 17, active ? 0xFF6A2FB0 : 0xFF1E1430, active ? 0xFF3C1470 : 0xFF140C20);
            int color = active || over(mouseX, mouseY, x, y, w, 18) ? 0xFFFFFF : s.color;
            g.pose().pushPose();
            // Long names shrink to fit their tab.
            float scale = Math.min(1, (w - 4f) / font.width(s.displayName()));
            g.pose().translate(x + w / 2f, y + 9 - 4 * scale, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, s.displayName(), -font.width(s.displayName()) / 2, 0, color);
            g.pose().popPose();
        }
    }

    private int nodeX(Spell s) { return left + MID_X + 4 + Math.round(s.treeX() * 30); }
    private int nodeY(Spell s) { return top + TREE_Y + s.treeY() * 42; }

    private Spell renderTree(GuiGraphics g, PlayerMagic magic, int mouseX, int mouseY) {
        List<Spell> spells = Spells.ofSchool(school);
        for (Spell spell : spells) {
            for (ResourceLocation id : spell.prerequisites()) {
                Spell parent = Spells.get(id);
                if (parent == null || parent.school() != school) continue;
                int color = magic.knows(parent) ? 0xFFB070FF : 0xFF4A3A60;
                int x1 = nodeX(parent) + 11, y1 = nodeY(parent) + 22, x2 = nodeX(spell) + 11, y2 = nodeY(spell);
                int bend = y2 - 9;
                g.vLine(x1, y1 - 1, bend + 1, color);
                g.hLine(Math.min(x1, x2), Math.max(x1, x2), bend, color);
                g.vLine(x2, bend - 1, y2, color);
                g.hLine(x2 - 1, x2 + 1, y2 - 2, color);
            }
        }
        Spell hovered = null;
        for (Spell spell : spells) {
            int x = nodeX(spell), y = nodeY(spell);
            boolean known = magic.knows(spell);
            boolean reachable = known || SpellEngine.meetsRequirements(magic, spell);
            Ui.node(g, spell, x, y, spell == selected ? Ui.GOLD : known ? Ui.GREEN : reachable ? Ui.PURPLE : Ui.LOCKED, reachable);
            if (known) mark(g, "✔", x + 15, y + 14, Ui.GREEN);
            if (over(mouseX, mouseY, x, y, 22, 22)) hovered = spell;
        }
        return hovered;
    }

    private void mark(GuiGraphics g, String text, int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.drawString(font, text, x, y, color);
        g.pose().popPose();
    }

    private ItemStack renderDetails(GuiGraphics g, LocalPlayer player, PlayerMagic magic, int mouseX, int mouseY) {
        int x = left + LEFT_X, y = top + TOP_Y;
        Ui.node(g, selected, x, y, Ui.GOLD, true);
        List<FormattedCharSequence> name = font.split(selected.displayName(), LEFT_W - 26);
        for (int i = 0; i < name.size(); i++) g.drawString(font, name.get(i), x + 26, y + 2 + i * 9, 0xFFFFFF);
        if (name.size() == 1) g.drawString(font, selected.school().displayName(), x + 26, y + 12, selected.school().color);

        y += 27;
        y = small(g, selected.description(), x, y, LEFT_W, TEXT) + 3;
        divider(g, x, y, LEFT_W);
        y += 4;
        y = small(g, Ui.costText(selected), x, y, LEFT_W, 0x6FD0FF);
        y = small(g, Component.translatable("screen.ancientarcana.cooldown", Ui.time(selected.cooldownSeconds())), x, y, LEFT_W, 0xFFC94D);
        small(g, Component.translatable("screen.ancientarcana.study_bonus", selected.studyBonus()), x, y, LEFT_W, 0xC89BFF);

        // Ingredients are anchored to the bottom, right above the button.
        int itemsY = top + H - 72;
        small(g, Component.translatable("screen.ancientarcana.items"), x, itemsY - 9, LEFT_W, DIM);
        ItemStack hovered = ItemStack.EMPTY;
        List<ItemStack> items = selected.ingredients();
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            int ix = x + i % 5 * 22, iy = itemsY + i / 5 * 20;
            boolean enough = player.getAbilities().instabuild || magic.knows(selected) || SpellEngine.count(player.getInventory(), stack) >= stack.getCount();
            g.fill(ix, iy, ix + 20, iy + 19, enough ? 0xFF5FAE46 : 0xFF8C3A3A);
            g.fill(ix + 1, iy + 1, ix + 19, iy + 18, 0xFF1A1028);
            g.renderItem(stack, ix + 2, iy + 1);
            g.renderItemDecorations(font, stack, ix + 2, iy + 1, Integer.toString(stack.getCount()));
            if (over(mouseX, mouseY, ix, iy, 20, 19)) hovered = stack;
        }

        boolean known = magic.knows(selected), can = canLearn(player, magic);
        int by = top + H - 28;
        g.fill(x, by, x + LEFT_W, by + 18, known ? Ui.GREEN : can ? Ui.PURPLE : Ui.LOCKED);
        boolean hot = can && over(mouseX, mouseY, x, by, LEFT_W, 18);
        g.fillGradient(x + 1, by + 1, x + LEFT_W - 1, by + 17, hot ? 0xFF8A45D8 : can ? 0xFF6A2FB0 : 0xFF221A2C, can ? 0xFF3C1470 : 0xFF17111E);
        g.drawCenteredString(font, Component.translatable(known ? "screen.ancientarcana.learned" : "screen.ancientarcana.learn"),
                x + LEFT_W / 2, by + 5, known ? Ui.GREEN : can ? 0xFFFFFF : DIM);
        return hovered;
    }

    private void renderStatus(GuiGraphics g, LocalPlayer player, PlayerMagic magic) {
        int x = left + RIGHT_X, y = top + TOP_Y;
        double max = MagicStats.maxMana(player, magic);
        boolean creative = player.getAbilities().instabuild;
        double mana = creative ? max : Math.min(max, magic.mana());
        g.drawString(font, Component.translatable("screen.ancientarcana.mana"), x, y, 0xFFFFFF);
        g.drawString(font, creative ? "∞" : (int) mana + " / " + (int) max, x, y + 11, TEXT);
        g.fill(x, y + 23, x + RIGHT_W, y + 31, 0xFF5A3F78);
        g.fill(x + 1, y + 24, x + RIGHT_W - 1, y + 30, 0xFF140C20);
        g.fillGradient(x + 1, y + 24, x + 1 + (int) ((RIGHT_W - 2) * (max <= 0 ? 0 : mana / max)), y + 30, 0xFF55C8FF, 0xFF2456C8);
        y = small(g, Component.translatable("screen.ancientarcana.natural_mana", (int) magic.naturalMaxMana()), x, y + 35, RIGHT_W, TEXT) + 4;

        divider(g, x, y, RIGHT_W);
        g.drawString(font, Component.translatable("screen.ancientarcana.requirements"), x, y + 5, TITLE);
        boolean enough = magic.naturalMaxMana() >= selected.requiredMana();
        y = requirement(g, Component.translatable("screen.ancientarcana.natural_mana", selected.requiredMana()), enough, x, y + 17) + 3;

        divider(g, x, y, RIGHT_W);
        g.drawString(font, Component.translatable("screen.ancientarcana.prerequisites"), x, y + 5, TITLE);
        y += 17;
        if (selected.prerequisites().isEmpty()) y = requirement(g, Component.literal("—"), true, x, y);
        for (ResourceLocation id : selected.prerequisites()) {
            Spell required = Spells.get(id);
            if (required != null) y = requirement(g, required.displayName(), magic.knows(required), x, y);
        }

        String[] legend = {"locked", "available", "selected", "learned"};
        int[] colors = {Ui.LOCKED, Ui.PURPLE, Ui.GOLD, Ui.GREEN};
        int ly = top + H - 10 - legend.length * 11;
        divider(g, x, ly - 5, RIGHT_W);
        for (int i = 0; i < legend.length; i++) {
            int yy = ly + i * 11;
            g.fill(x + 2, yy, x + 10, yy + 8, colors[i]);
            g.fill(x + 3, yy + 1, x + 9, yy + 7, 0xFF1A1028);
            small(g, Component.translatable("screen.ancientarcana.legend." + legend[i]), x + 15, yy + 1, RIGHT_W - 15, DIM);
        }
    }

    private int requirement(GuiGraphics g, Component text, boolean met, int x, int y) {
        g.drawString(font, met ? "✔" : "✘", x, y - 1, met ? Ui.GREEN : BAD);
        return small(g, text, x + 11, y + 1, RIGHT_W - 11, met ? TEXT : BAD) + 2;
    }

    private void divider(GuiGraphics g, int x, int y, int w) {
        g.fill(x, y, x + w, y + 1, 0xFF6B4A1E);
    }

    /** Wrapped text at 3/4 scale. @return the y coordinate after the last line */
    private int small(GuiGraphics g, Component text, int x, int y, int w, int color) {
        final float scale = 0.75f;
        for (FormattedCharSequence line : font.split(text, (int) (w / scale))) {
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, line, 0, 0, color);
            g.pose().popPose();
            y += 8;
        }
        return y;
    }

    // ------------------------------------------------------------------ input

    private boolean canLearn(LocalPlayer player, PlayerMagic magic) {
        return !magic.knows(selected) && (player.getAbilities().instabuild
                || SpellEngine.meetsRequirements(magic, selected) && SpellEngine.hasIngredients(player.getInventory(), selected));
    }

    private static boolean over(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0 || minecraft == null || minecraft.player == null) return super.mouseClicked(mx, my, button);
        for (School s : School.values()) {
            if (over(mx, my, tabX(s), top + TOP_Y, MID_W / 3 - 2, 18)) {
                school = s;
                if (selected.school() != s) selected = Spells.ofSchool(s).get(0);
                Ui.click();
                return true;
            }
        }
        for (Spell spell : Spells.ofSchool(school)) {
            if (over(mx, my, nodeX(spell), nodeY(spell), 22, 22)) {
                selected = spell;
                Ui.click();
                return true;
            }
        }
        if (over(mx, my, left + LEFT_X, top + H - 28, LEFT_W, 18) && canLearn(minecraft.player, MagicCapability.get(minecraft.player))) {
            Network.toServer(new LearnSpellPacket(pos, selected.id()));
            Ui.click();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (minecraft != null && minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean isPauseScreen() { return false; }
}
