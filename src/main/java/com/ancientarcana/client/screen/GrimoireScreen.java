package com.ancientarcana.client.screen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.client.ClientSetup;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.registry.ModEnchantments;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.Spells;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.ArrayList;
import java.util.List;

/**
 * The grimoire as a two-page guide. Numbers, spells, requirements and enchantments are read from the live
 * definitions and the synchronised config, so the text can never disagree with the rules.
 */
public final class GrimoireScreen extends Screen {
    private static final ResourceLocation BACKGROUND = AncientArcana.id("textures/gui/grimoire.png");
    private static final int W = 292, H = 196, PAGE_W = 116, PAGE_H = 154, PAGE_Y = 18, LEFT_PAGE = 18, RIGHT_PAGE = 158;
    private static final int INK = 0x3A2414, HEADING = 0x5B1A8C, FADED = 0x8A7050;
    private static int lastSpread;

    /** A piece of content with a fixed height. */
    private interface Block {
        int height();
        void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY);
        /** Page opened when clicked, or -1. */
        default int link() { return -1; }
    }

    private final List<List<Block>> pages = new ArrayList<>();
    private final List<Component> chapterNames = new ArrayList<>();
    private final List<Integer> chapterPages = new ArrayList<>();
    private int used;
    private int spread;
    private int left, top;
    private ItemStack tooltip = ItemStack.EMPTY;

    public GrimoireScreen() {
        super(Component.translatable("item.ancientarcana.ancient_grimoire"));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(0, (height - H) / 2);
        build();
        spread = Math.min(lastSpread, (pages.size() - 1) / 2);
    }

    // ------------------------------------------------------------------ content

    private void build() {
        pages.clear();
        chapterNames.clear();
        chapterPages.clear();
        newPage(); // cover
        title(title);
        text("intro");
        newPage(); // table of contents, filled at the end

        chapter("mana");
        text("mana", AAConfig.BASE_MANA.get());
        text("mana.regen", Ui.number(AAConfig.REGEN_FLAT.get()), Ui.number(AAConfig.REGEN_PERCENT.get() * 100));
        chapter("progress");
        text("progress.practice", Ui.number(AAConfig.PRACTICE_RATE.get() * 100));
        text("progress.study");
        for (int required : new int[]{100, 300, 500, 700, 900}) {
            Spells.all().stream().filter(s -> s.requiredMana() >= required && s.requiredMana() < required + 200 || required == 900 && s.requiredMana() >= 900)
                    .findFirst().ifPresent(s -> text("progress.study_line", required, s.studyBonus()));
        }
        text("progress.limit", AAConfig.NATURAL_MANA_CAP.get());

        chapter("scriptorium");
        text("scriptorium.craft");
        recipe();
        text("scriptorium.use");
        text("scriptorium.learn");

        chapter("casting");
        text("casting.controls", ClientSetup.SPELL_MENU.getTranslatedKeyMessage(), ClientSetup.CAST.getTranslatedKeyMessage());
        text("casting.interact");
        text("casting.cooldown");
        text("casting.channel", Ui.number(AAConfig.CHANNEL_INTERVAL.get() / 20.0));

        chapter("glove");
        items(List.of(new ItemStack(ModItems.ANCIENT_SPELL_GLOVE.get())));
        text("glove", percent(AAConfig.GLOVE_POWER.get() - 1), percent(AAConfig.GLOVE_RANGE.get() - 1));

        for (School school : School.values()) {
            chapterNames.add(Component.translatable("grimoire.ancientarcana.school", school.displayName()));
            newPage();
            chapterPages.add(pages.size() - 1);
            title(chapterNames.get(chapterNames.size() - 1));
            text("school." + school.key());
            Spells.ofSchool(school).forEach(this::spell);
        }

        chapter("raise_dead");
        items(List.of(new ItemStack(Items.SKELETON_SKULL), new ItemStack(Items.ZOMBIE_HEAD)));
        text(AAConfig.CATALYST_EACH_CAST.get() ? "raise_dead.each_cast" : "raise_dead.permanent");
        Spell raise = Spells.get(AncientArcana.id("raise_dead"));
        if (raise != null) text("raise_dead.cost", Ui.number(raise.manaCost()), Ui.number(raise.param("duration_seconds")));

        chapter("enchantments");
        text("enchantments");
        ModEnchantments.ENCHANTMENTS.getEntries().forEach(entry -> {
            Enchantment e = entry.get();
            String path = entry.getId().getPath();
            double per = AAConfig.enchantPerLevel(path);
            subtitle(Component.translatable("grimoire.ancientarcana.enchantment_line", Component.translatable(e.getDescriptionId()),
                    Component.translatable("enchantment.level." + e.getMaxLevel())));
            paragraph(Component.translatable(e.getDescriptionId() + ".desc", path.equals("max_mana") ? Ui.number(per) : percent(per)), INK);
        });

        used = 0;
        List<Block> contents = pages.get(1);
        contents.add(new Line(Component.translatable("grimoire.ancientarcana.contents").getVisualOrderText(), HEADING, 14, -1));
        for (int i = 0; i < chapterNames.size(); i++) {
            contents.add(new Line(Component.literal("• ").append(chapterNames.get(i)).getVisualOrderText(), INK, 12, chapterPages.get(i)));
        }
    }

    private static String percent(double fraction) {
        return Ui.number(Math.round(fraction * 1000) / 10.0) + "%";
    }

    private void newPage() {
        pages.add(new ArrayList<>());
        used = 0;
    }

    private void add(Block block) {
        // Spacing never opens a page, nor starts one.
        if (block instanceof Gap && (used == 0 || used + block.height() > PAGE_H)) return;
        if (used + block.height() > PAGE_H) newPage();
        pages.get(pages.size() - 1).add(block);
        used += block.height();
    }

    private void chapter(String key) {
        Component name = Component.translatable("grimoire.ancientarcana." + key + ".title");
        newPage();
        chapterNames.add(name);
        chapterPages.add(pages.size() - 1);
        title(name);
    }

    private void title(Component text) {
        font.split(text, PAGE_W).forEach(line -> add(new Line(line, HEADING, 10, -1)));
        add(new Gap(4, true));
    }

    private void subtitle(Component text) {
        List<FormattedCharSequence> lines = font.split(text, PAGE_W);
        // Never leave a heading alone at the bottom of a page.
        if (used + lines.size() * 10 + 20 > PAGE_H) newPage();
        lines.forEach(line -> add(new Line(line, HEADING, 10, -1)));
    }

    private void text(String key, Object... args) {
        paragraph(Component.translatable("grimoire.ancientarcana." + key, args), INK);
    }

    private void paragraph(Component text, int color) {
        font.split(text, PAGE_W).forEach(line -> add(new Line(line, color, 9, -1)));
        add(new Gap(4, false));
    }

    /** Text lines without trailing space, so that a spell fits on one page. */
    private void compact(Component text) {
        font.split(text, PAGE_W).forEach(line -> add(new Line(line, INK, 9, -1)));
    }

    private void spell(Spell spell) {
        newPage();
        add(new SpellHeader(spell));
        paragraph(spell.description(), INK);
        compact(Ui.costText(spell));
        compact(Component.translatable("screen.ancientarcana.cooldown", Ui.time(spell.cooldownSeconds())));
        compact(Component.translatable("grimoire.ancientarcana.requires_mana", spell.requiredMana()));
        if (!spell.prerequisites().isEmpty()) {
            Component names = spell.prerequisites().stream().map(Spells::get).filter(java.util.Objects::nonNull).map(s -> (Component) s.displayName())
                    .reduce((a, b) -> a.copy().append(", ").append(b)).orElse(Component.empty());
            compact(Component.translatable("grimoire.ancientarcana.requires", names));
        }
        add(new Gap(3, false));
        items(spell.ingredients());
    }

    private void items(List<ItemStack> stacks) {
        for (int i = 0; i < stacks.size(); i += 6) add(new ItemRow(stacks.subList(i, Math.min(stacks.size(), i + 6))));
        add(new Gap(3, false));
    }

    private void recipe() {
        ItemStack plank = new ItemStack(Items.OAK_PLANKS), log = new ItemStack(Items.OAK_LOG), book = new ItemStack(ModItems.ANCIENT_GRIMOIRE.get());
        add(new ItemRow(List.of(plank, plank, plank)));
        add(new ItemRow(List.of(log, book, log)));
        add(new ItemRow(List.of(log, ItemStack.EMPTY, log)));
        add(new Gap(3, false));
    }

    // ------------------------------------------------------------------ blocks

    private final class Line implements Block {
        private final FormattedCharSequence text;
        private final int color, height, link;

        Line(FormattedCharSequence text, int color, int height, int link) {
            this.text = text;
            this.color = color;
            this.height = height;
            this.link = link;
        }

        @Override public int height() { return height; }
        @Override public int link() { return link; }

        @Override
        public void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            boolean hover = link >= 0 && over(mouseX, mouseY, x, y, PAGE_W, height);
            g.drawString(font, text, x, y, hover ? 0xA050E0 : color, false);
        }
    }

    private record Gap(int height, boolean rule) implements Block {
        @Override
        public void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            if (rule) g.fill(x, y, x + PAGE_W, y + 1, 0x80805030);
        }
    }

    private final class SpellHeader implements Block {
        private final Spell spell;

        SpellHeader(Spell spell) { this.spell = spell; }

        @Override public int height() { return 26; }

        @Override
        public void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            boolean known = minecraft != null && minecraft.player != null && MagicCapability.get(minecraft.player).knows(spell);
            Ui.node(g, spell, x, y, known ? Ui.GREEN : 0xFF6B4A1E, true);
            List<FormattedCharSequence> lines = font.split(spell.displayName(), PAGE_W - 27);
            for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), x + 27, y + (lines.size() == 1 ? 7 : 2) + i * 10, HEADING, false);
        }
    }

    private final class ItemRow implements Block {
        private final List<ItemStack> stacks;

        ItemRow(List<ItemStack> stacks) { this.stacks = stacks; }

        @Override public int height() { return 19; }

        @Override
        public void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            for (int i = 0; i < stacks.size(); i++) {
                int ix = x + i * 19;
                g.fill(ix, y, ix + 18, y + 18, 0x40805030);
                ItemStack stack = stacks.get(i);
                if (stack.isEmpty()) continue;
                g.renderItem(stack, ix + 1, y + 1);
                g.renderItemDecorations(font, stack, ix + 1, y + 1);
                if (over(mouseX, mouseY, ix, y, 18, 18)) tooltip = stack;
            }
        }
    }

    // ------------------------------------------------------------------ screen

    private static boolean over(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.blit(BACKGROUND, left, top, W, H, 0, 0, W, H, 512, 256);
        tooltip = ItemStack.EMPTY;
        for (int side = 0; side < 2; side++) {
            int index = spread * 2 + side;
            if (index >= pages.size()) continue;
            int x = left + (side == 0 ? LEFT_PAGE : RIGHT_PAGE), y = top + PAGE_Y;
            for (Block block : pages.get(index)) {
                block.draw(g, x, y, mouseX, mouseY);
                y += block.height();
            }
            String number = Integer.toString(index + 1);
            g.drawString(font, number, x + (PAGE_W - font.width(number)) / 2, top + H - 24, FADED, false);
        }
        arrow(g, "«", 0, spread > 0, mouseX, mouseY);
        arrow(g, "»", 1, (spread + 1) * 2 < pages.size(), mouseX, mouseY);
        if (!tooltip.isEmpty()) g.renderTooltip(font, tooltip, mouseX, mouseY);
    }

    private int arrowX(int side) { return left + (side == 0 ? 16 : W - 28); }

    private void arrow(GuiGraphics g, String text, int side, boolean enabled, int mouseX, int mouseY) {
        if (!enabled) return;
        boolean hover = over(mouseX, mouseY, arrowX(side) - 4, top + H - 28, 18, 16);
        g.drawString(font, text, arrowX(side), top + H - 24, hover ? 0xA050E0 : HEADING, false);
    }

    private void turnTo(int newSpread) {
        if (newSpread < 0 || newSpread * 2 >= pages.size() || newSpread == spread) return;
        spread = lastSpread = newSpread;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 1) {
            turnTo(0); // back to the contents
            return true;
        }
        if (over(mx, my, arrowX(0) - 4, top + H - 28, 18, 16)) turnTo(spread - 1);
        else if (over(mx, my, arrowX(1) - 4, top + H - 28, 18, 16)) turnTo(spread + 1);
        else {
            for (int side = 0; side < 2; side++) {
                int index = spread * 2 + side;
                if (index >= pages.size()) continue;
                int x = left + (side == 0 ? LEFT_PAGE : RIGHT_PAGE), y = top + PAGE_Y;
                for (Block block : pages.get(index)) {
                    if (block.link() >= 0 && over(mx, my, x, y, PAGE_W, block.height())) {
                        turnTo(block.link() / 2);
                        return true;
                    }
                    y += block.height();
                }
            }
            return super.mouseClicked(mx, my, button);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        turnTo(spread - (int) Math.signum(delta));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (minecraft != null && minecraft.options.keyInventory.matches(key, scan)) onClose();
        else if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT || key == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_UP) turnTo(spread - 1);
        else if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT || key == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN) turnTo(spread + 1);
        else return super.keyPressed(key, scan, modifiers);
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
}
