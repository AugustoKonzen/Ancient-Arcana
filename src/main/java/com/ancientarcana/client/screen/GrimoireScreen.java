package com.ancientarcana.client.screen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.beyond.ConvergenceStructure;
import com.ancientarcana.client.GhostStructure;
import com.ancientarcana.client.screen.GrimoireBook.Category;
import com.ancientarcana.client.screen.GrimoireBook.Entry;
import com.ancientarcana.client.screen.GrimoireBook.Icon;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.spell.Spell;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The grimoire as an open book: a cover with one icon per category, the entries of each category, the entries
 * themselves and a searchable index. The contents come from {@link GrimoireBook}; this class lays them out in pages.
 */
public final class GrimoireScreen extends Screen {
    private static final ResourceLocation TEXTURE = AncientArcana.id("textures/gui/grimoire.png");
    private static final int W = 292, H = 196, PAGE_W = 116, PAGE_H = 154, PAGE_Y = 18, LEFT_PAGE = 18, RIGHT_PAGE = 158, RIBBON = 30;
    private static final int INK = 0xFF3A2414, HEADING = 0xFF5B1A8C, HOVER = 0xFFA050E0, FADED = 0xFF8A7050;
    private static final String HOME = "home", CATEGORY = "category/", ENTRY = "entry/", GHOST = "ghost";

    /** What is open: the cover, a category (the index is one) or an entry, and which pair of pages of it. */
    private record View(String target, int spread) {}

    // Kept between openings, like a bookmark.
    private static View view = new View(HOME, 0);
    private static final Deque<View> HISTORY = new ArrayDeque<>();
    private static String query = "";

    private GrimoireBook book;
    private final List<List<Block>> pages = new ArrayList<>();
    private Component ribbonTitle = Component.empty(), ribbonSubtitle = Component.empty();
    private EditBox search;
    private int used, left, top;
    private List<Component> tooltip = List.of();
    private ItemStack tooltipItem = ItemStack.EMPTY;

    public GrimoireScreen() {
        super(Component.translatable("item.ancientarcana.ancient_grimoire"));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(0, (height - H) / 2);
        boolean present = minecraft != null && minecraft.player != null;
        book = new GrimoireBook(present ? MagicCapability.get(minecraft.player) : new PlayerMagic(), present && minecraft.player.getAbilities().instabuild);
        search = new EditBox(font, left + LEFT_PAGE + 4, 0, PAGE_W - 8, 10, Component.translatable("grimoire.ancientarcana.search"));
        search.setBordered(false);
        search.setMaxLength(40);
        search.setTextColor(0xFFF3E6C4);
        search.setValue(query);
        search.setResponder(text -> {
            if (text.equals(query)) return;
            query = text;
            show(new View(view.target, 0));
        });
        addWidget(search);
        show(view);
    }

    @Override
    public void tick() { search.tick(); }

    // ------------------------------------------------------------------ navigation

    private boolean isIndex() { return view.target.equals(CATEGORY + GrimoireBook.INDEX); }

    private void show(View wanted) {
        view = wanted;
        layout();
        int last = (pages.size() - 1) / 2;
        if (view.spread > last) view = new View(view.target, last);
        search.setVisible(isIndex() && view.spread == 0);
        search.setFocused(search.isVisible());
        setFocused(search.isVisible() ? search : null);
    }

    private void open(String target) {
        HISTORY.push(view);
        show(new View(target, 0));
        pageSound();
    }

    private void back() {
        if (view.target.equals(HOME)) return;
        show(HISTORY.isEmpty() ? new View(HOME, 0) : HISTORY.pop());
        pageSound();
    }

    /** Starts the projection of the structure, or ends the one there is. */
    private void project() {
        pageSound();
        if (GhostStructure.isActive()) {
            GhostStructure.stop();
            return;
        }
        GhostStructure.start();
        onClose();
    }

    private boolean canTurn(int by) { return view.spread + by >= 0 && (view.spread + by) * 2 < pages.size(); }

    private void turn(int by) {
        if (!canTurn(by)) return;
        show(new View(view.target, view.spread + by));
        pageSound();
    }

    private static void pageSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
    }

    // ------------------------------------------------------------------ layout

    private void layout() {
        pages.clear();
        newPage();
        add(new Space(RIBBON)); // every view starts under the ribbon
        if (view.target.startsWith(ENTRY)) {
            Entry entry = book.entry(view.target.substring(ENTRY.length()));
            if (entry != null) {
                layout(entry);
                return;
            }
        } else if (view.target.startsWith(CATEGORY)) {
            Category category = book.category(view.target.substring(CATEGORY.length()));
            if (category != null) {
                layout(category);
                return;
            }
        }
        view = new View(HOME, 0);
        layoutHome();
    }

    private void layoutHome() {
        ribbon(title, Component.translatable("grimoire.ancientarcana.subtitle"));
        paragraph(Component.translatable("grimoire.ancientarcana.intro"));
        add(new Progress());
        newPage();
        pageTitle(Component.translatable("grimoire.ancientarcana.categories"));
        CategoryGrid grid = new CategoryGrid();
        add(grid);
        add(new Rule());
        add(new Caption(grid));
    }

    private void layout(Category category) {
        ribbon(category.title(), category.parent() == null ? title : category.parent().title());
        boolean index = category.id().equals(GrimoireBook.INDEX);
        if (!index) add(new BigIcon(category.icon()));
        paragraph(category.description());
        if (index) add(new SearchBox());
        newPage();
        pageTitle(Component.translatable("grimoire.ancientarcana." + (index ? "results" : "entries")));
        List<Entry> entries = index ? book.search(query) : category.entries();
        if (entries.isEmpty() && category.children().isEmpty()) paragraph(Component.translatable("grimoire.ancientarcana.no_results"));
        category.children().forEach(part -> add(new Row(part)));
        entries.forEach(entry -> add(new Row(entry)));
        for (int i = 0; i < category.unknown(); i++) add(new UnknownRow());
    }

    private void layout(Entry entry) {
        ribbon(entry.title(), entry.category().title());
        GrimoireBook.Part previous = null;
        for (GrimoireBook.Part part : entry.parts()) {
            if (part instanceof GrimoireBook.Text && (previous instanceof GrimoireBook.Link || previous instanceof GrimoireBook.Stat)) add(new Space(4));
            previous = part;
            if (part instanceof GrimoireBook.Text text) paragraph(text.text());
            else if (part instanceof GrimoireBook.Stat stat) font.split(stat.text(), PAGE_W).forEach(line -> add(new Line(line, 9, INK)));
            else if (part instanceof GrimoireBook.Heading heading) heading(heading.text());
            else if (part instanceof GrimoireBook.Link link) add(new Line(fit(link.text(), PAGE_W - 11), 11, link.entry()));
            else if (part instanceof GrimoireBook.ItemRow row) items(row.stacks());
            else if (part instanceof GrimoireBook.Recipe recipe) recipe(recipe.id());
            else if (part instanceof GrimoireBook.Centered centered) add(new Centered(centered.text()));
            else if (part instanceof GrimoireBook.Plan plan) add(new Plan(plan.y()));
            else if (part instanceof GrimoireBook.Structure) add(new Structure());
            else if (part instanceof GrimoireBook.Portrait portrait) add(new Portrait(portrait.spell()));
            else if (part instanceof GrimoireBook.PageBreak) newPage();
        }
    }

    private void ribbon(Component title, Component subtitle) {
        ribbonTitle = title;
        ribbonSubtitle = subtitle;
    }

    private void newPage() {
        pages.add(new ArrayList<>());
        used = 0;
    }

    private void add(Block block) {
        if (used + block.height > PAGE_H) {
            // Spacing never opens a page.
            if (block instanceof Space) return;
            newPage();
        }
        pages.get(pages.size() - 1).add(block);
        used += block.height;
    }

    private void pageTitle(Component text) {
        add(new Title(text));
        add(new Rule());
    }

    private void heading(Component text) {
        // Never leave a heading alone at the bottom of a page.
        if (used + 54 > PAGE_H) newPage();
        if (used > 0) add(new Space(3));
        font.split(text, PAGE_W).forEach(line -> add(new Line(line, 11, HEADING)));
    }

    private void paragraph(Component text) {
        List<FormattedCharSequence> lines = font.split(text, PAGE_W);
        // Paragraphs are only split when they are longer than a page.
        if (used + lines.size() * 9 > PAGE_H && lines.size() * 9 <= PAGE_H) newPage();
        lines.forEach(line -> add(new Line(line, 9, INK)));
        add(new Space(4));
    }

    private void items(List<ItemStack> stacks) {
        for (int i = 0; i < stacks.size(); i += 6) add(new ItemRow(stacks.subList(i, Math.min(stacks.size(), i + 6))));
        add(new Space(4));
    }

    private void recipe(ResourceLocation id) {
        if (minecraft == null || minecraft.level == null) return;
        minecraft.level.getRecipeManager().byKey(id).ifPresent(recipe -> {
            if (recipe.getIngredients().size() > 9) return;
            // Shapeless recipes may leave part of the grid empty.
            NonNullList<Ingredient> grid = NonNullList.withSize(9, Ingredient.EMPTY);
            for (int i = 0; i < recipe.getIngredients().size(); i++) grid.set(recipe instanceof net.minecraftforge.common.crafting.IShapedRecipe<?> shaped ? i / shaped.getRecipeWidth() * 3 + i % shaped.getRecipeWidth() : i, recipe.getIngredients().get(i));
            add(new Crafting(grid, recipe.getResultItem(minecraft.level.registryAccess())));
            add(new Space(4));
        });
    }

    // ------------------------------------------------------------------ blocks

    /** A piece of a page with a fixed height. */
    private abstract static class Block {
        final int height;

        Block(int height) { this.height = height; }

        abstract void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY);

        /** @return what a click there opens, or null */
        String click(int x, int y, double mouseX, double mouseY) { return null; }
    }

    private static final class Space extends Block {
        Space(int height) { super(height); }
        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {}
    }

    private static final class Rule extends Block {
        Rule() { super(12); }
        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) { sprite(g, x + 3, y + 1, 160, 200, 110, 7); }
    }

    private final class Title extends Block {
        private final Component text;

        Title(Component text) {
            super(11);
            this.text = text;
        }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            g.drawString(font, text, x + (PAGE_W - font.width(text)) / 2, y, HEADING, false);
        }
    }

    private final class Line extends Block {
        private final FormattedCharSequence text;
        private final int color;
        private final String entry;

        Line(FormattedCharSequence text, int height, int color) {
            super(height);
            this.text = text;
            this.color = color;
            this.entry = null;
        }

        /** A link to another entry. */
        Line(FormattedCharSequence text, int height, String entry) {
            super(height);
            this.text = text;
            this.color = HEADING;
            this.entry = entry;
        }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            if (entry == null) {
                g.drawString(font, text, x, y, color, false);
                return;
            }
            boolean hover = over(mouseX, mouseY, x, y, PAGE_W, height);
            g.drawString(font, "»", x + 2, y, FADED, false);
            int end = g.drawString(font, text, x + 11, y, hover ? HOVER : color, false);
            g.fill(x + 11, y + 9, end, y + 10, hover ? HOVER : 0x605B1A8C);
        }

        @Override String click(int x, int y, double mouseX, double mouseY) {
            return entry != null && over(mouseX, mouseY, x, y, PAGE_W, height) ? ENTRY + entry : null;
        }
    }

    private final class ItemRow extends Block {
        private final List<ItemStack> stacks;

        ItemRow(List<ItemStack> stacks) {
            super(19);
            this.stacks = stacks;
        }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            int start = x + (PAGE_W - stacks.size() * 19 + 1) / 2;
            for (int i = 0; i < stacks.size(); i++) slot(g, stacks.get(i), start + i * 19, y, mouseX, mouseY);
        }
    }

    private final class Crafting extends Block {
        private final List<Ingredient> ingredients;
        private final ItemStack result;

        Crafting(List<Ingredient> ingredients, ItemStack result) {
            super(57);
            this.ingredients = ingredients;
            this.result = result;
        }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            int turn = (int) (net.minecraft.Util.getMillis() / 1000 % 100000);
            for (int i = 0; i < 9; i++) {
                ItemStack[] options = ingredients.get(i).getItems();
                slot(g, options.length == 0 ? ItemStack.EMPTY : options[turn % options.length], x + 10 + i % 3 * 19, y + i / 3 * 19, mouseX, mouseY);
            }
            sprite(g, x + 70, y + 23, 280, 200, 18, 10);
            slot(g, result, x + 91, y + 19, mouseX, mouseY);
        }
    }

    private final class Centered extends Block {
        private final Component text;

        Centered(Component text) {
            super(9);
            this.text = text;
        }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) { g.drawString(font, text, x + (PAGE_W - font.width(text)) / 2, y, INK, false); }
    }

    /** A layer of the Arcane Convergence from above, with the entrance at the bottom. The same definition the ritual checks. */
    private final class Plan extends Block {
        private static final int CELL = 10;
        private final int layer;

        Plan(int layer) {
            super(11 * CELL + 3);
            this.layer = layer;
        }

        private static ResourceLocation texture(ConvergenceStructure.Kind kind) {
            return AncientArcana.id("textures/block/" + switch (kind) {
                case ALTAR -> "convergence_altar_top";
                case PEDESTAL -> "core_pedestal_top";
                case STONE -> "convergence_stone";
                case BRICKS, SLAB -> "convergence_bricks";
                case RUNE -> "convergence_rune_lit";
                case PILLAR -> "convergence_pillar_top";
            } + ".png");
        }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            int left = x + (PAGE_W - 11 * CELL) / 2;
            for (int i = 0; i <= 11; i++) {
                g.fill(left + i * CELL, y, left + i * CELL + 1, y + 11 * CELL + 1, 0x30805030);
                g.fill(left, y + i * CELL, left + 11 * CELL + 1, y + i * CELL + 1, 0x30805030);
            }
            for (BlockPos rift : ConvergenceStructure.CIRCLE.interior()) if (rift.getY() == layer) {
                int cx = left + (rift.getX() + 5) * CELL, cy = y + (rift.getZ() + 5) * CELL;
                g.fill(cx + 1, cy + 1, cx + CELL, cy + CELL, 0x909A4DFF);
                if (over(mouseX, mouseY, cx, cy, CELL, CELL)) tooltip = List.of(Component.translatable("grimoire.ancientarcana.circle.rift"));
            }
            for (ConvergenceStructure.Part part : ConvergenceStructure.CIRCLE.parts()) {
                if (part.offset().getY() != layer) continue;
                int cx = left + (part.offset().getX() + 5) * CELL, cy = y + (part.offset().getZ() + 5) * CELL;
                g.blit(texture(part.kind()), cx + 1, cy + 1, CELL - 1, CELL - 1, 0, 0, 16, 16, 16, 16);
                if (!over(mouseX, mouseY, cx, cy, CELL, CELL)) continue;
                g.fill(cx + 1, cy + 1, cx + CELL, cy + CELL, 0x60FFFFFF);
                tooltip = List.of(part.kind().block().getName());
            }
        }
    }

    /** The Arcane Convergence, turning slowly, over the button that projects it. */
    private final class Structure extends Block {
        private static final int VIEW = 74;

        Structure() { super(VIEW + 16); }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            g.fill(x, y, x + PAGE_W, y + VIEW, 0xFF6B4A1E);
            g.fillGradient(x + 1, y + 1, x + PAGE_W - 1, y + VIEW - 1, 0xFF8F7AB8, 0xFF5A4680);
            g.flush();
            var pose = g.pose();
            pose.pushPose();
            pose.translate(x + PAGE_W / 2f, y + VIEW / 2f + 4, 150);
            pose.scale(6.6f, -6.6f, 6.6f);
            pose.mulPose(Axis.XP.rotationDegrees(32));
            pose.mulPose(Axis.YP.rotationDegrees(net.minecraft.Util.getMillis() / 40 % 360));
            pose.translate(-0.5, 0, -0.5);
            var blocks = Minecraft.getInstance().getBlockRenderer();
            Lighting.setupForFlatItems();
            for (ConvergenceStructure.Part part : ConvergenceStructure.CIRCLE.parts()) {
                BlockPos pos = ConvergenceStructure.CIRCLE.at(BlockPos.ZERO, Direction.NORTH, part.offset());
                pose.pushPose();
                pose.translate(pos.getX(), pos.getY(), pos.getZ());
                blocks.renderSingleBlock(part.state(Direction.NORTH), pose, g.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
            g.flush();
            Lighting.setupFor3DItems();
            pose.popPose();

            boolean hover = over(mouseX, mouseY, x, y + VIEW + 1, PAGE_W, 13);
            g.fill(x, y + VIEW + 1, x + PAGE_W, y + VIEW + 14, hover ? 0xFF6A25A8 : 0xFF2A1238);
            g.drawCenteredString(font, Component.translatable("grimoire.ancientarcana." + (GhostStructure.isActive() ? "hide_ghost" : "show_ghost")), x + PAGE_W / 2, y + VIEW + 4, 0xFFFFD24A);
        }

        @Override String click(int x, int y, double mouseX, double mouseY) { return over(mouseX, mouseY, x, y, PAGE_W, height) ? GHOST : null; }
    }

    private final class Portrait extends Block {
        private final Spell spell;

        Portrait(Spell spell) {
            super(37);
            this.spell = spell;
        }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            int px = x + (PAGE_W - 36) / 2;
            boolean known = minecraft != null && minecraft.player != null && MagicCapability.get(minecraft.player).knows(spell);
            g.fill(px, y, px + 36, y + 36, known ? Ui.GREEN : 0xFF6B4A1E);
            g.fill(px + 1, y + 1, px + 35, y + 35, 0xFF1A1028);
            g.blit(spell.icon(), px + 2, y + 2, 0, 0, 32, 32, 32, 32);
            if (known && over(mouseX, mouseY, px, y, 36, 36)) tooltip = List.of(Component.translatable("screen.ancientarcana.learned"));
        }
    }

    private final class BigIcon extends Block {
        private final Icon icon;

        BigIcon(Icon icon) {
            super(40);
            this.icon = icon;
        }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) { icon(g, icon, x + (PAGE_W - 32) / 2, y + 2, 32); }
    }

    /** A line of the contents, which opens an entry or a part of the category. */
    private final class Row extends Block {
        private final Icon icon;
        private final Component text;
        private final String target;
        private final boolean part;

        Row(Entry entry) { this(entry.icon(), entry.title(), ENTRY + entry.id(), false); }

        Row(Category category) { this(category.icon(), category.title(), CATEGORY + category.id(), true); }

        private Row(Icon icon, Component text, String target, boolean part) {
            super(12);
            this.icon = icon;
            this.text = text;
            this.target = target;
            this.part = part;
        }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            boolean hover = over(mouseX, mouseY, x, y, PAGE_W, height);
            if (hover) g.fill(x, y, x + PAGE_W, y + 12, 0x305B1A8C);
            icon(g, icon, x + 2, y + 1, 10);
            if (part) g.drawString(font, "»", x + PAGE_W - 8, y + 2, hover ? HOVER : FADED, false);
            g.drawString(font, fit(text, PAGE_W - (part ? 28 : 18)), x + 16, y + 2, hover ? HOVER : INK, false);
        }

        @Override String click(int x, int y, double mouseX, double mouseY) {
            return over(mouseX, mouseY, x, y, PAGE_W, height) ? target : null;
        }
    }

    /** Something the reader has yet to discover. It cannot be opened and says nothing else. */
    private final class UnknownRow extends Block {
        UnknownRow() { super(12); }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            g.fill(x + 2, y + 1, x + 12, y + 11, 0xFF1A1028);
            g.drawString(font, "?", x + 5, y + 2, 0xFF8F7AA6, false);
            g.drawString(font, "?", x + 16, y + 2, FADED, false);
        }
    }

    /** Only secrets already hinted at count as missing; before that the bar is full. */
    private final class Progress extends Block {
        Progress() { super(24); }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            int known = book.entries().size(), total = known + book.unknown();
            g.drawString(font, Component.translatable("grimoire.ancientarcana.unlocked"), x, y, INK, false);
            g.fill(x, y + 11, x + PAGE_W, y + 23, 0xFF2A1238);
            g.fillGradient(x + 1, y + 12, x + 1 + (PAGE_W - 2) * known / total, y + 22, 0xFFB877F2, 0xFF6A25A8);
            g.drawCenteredString(font, known + " / " + total, x + PAGE_W / 2, y + 13, 0xFFFFFFFF);
        }
    }

    /** One icon per category; they are faded until the mouse is over them. */
    private final class CategoryGrid extends Block {
        private static final int CELL_H = 26;
        // Always two rows, so that the caption fits below.
        private final int columns = (book.categories.size() + 1) / 2, cellWidth = PAGE_W / columns;
        private final float[] glow = new float[book.categories.size()];
        private Category hovered;

        CategoryGrid() { super(2 * CELL_H + 2); }

        private int at(int x, int y, double mouseX, double mouseY) {
            for (int i = 0; i < glow.length; i++) {
                if (over(mouseX, mouseY, x + i % columns * cellWidth, y + i / columns * CELL_H, cellWidth, CELL_H)) return i;
            }
            return -1;
        }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            int over = at(x, y, mouseX, mouseY);
            hovered = over < 0 ? null : book.categories.get(over);
            float step = Minecraft.getInstance().getDeltaFrameTime() / 4;
            for (int i = 0; i < glow.length; i++) {
                glow[i] = net.minecraft.util.Mth.clamp(glow[i] + (i == over ? step : -step), 0, 1);
                int ix = x + i % columns * cellWidth + (cellWidth - 16) / 2, iy = y + i / columns * CELL_H + 5 - Math.round(glow[i] * 2);
                icon(g, book.categories.get(i).icon(), ix, iy, 16);
                int veil = (int) (0x70 * (1 - glow[i]));
                if (veil < 4) continue;
                g.pose().pushPose();
                g.pose().translate(0, 0, 200); // above the items
                g.fill(ix, iy, ix + 16, iy + 16, veil << 24 | 0xE8DAB6);
                g.pose().popPose();
            }
        }

        @Override String click(int x, int y, double mouseX, double mouseY) {
            int i = at(x, y, mouseX, mouseY);
            return i < 0 ? null : CATEGORY + book.categories.get(i).id();
        }
    }

    /** Name and summary of the category under the mouse. */
    private final class Caption extends Block {
        private final CategoryGrid grid;

        Caption(CategoryGrid grid) {
            super(60);
            this.grid = grid;
        }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            Category category = grid.hovered;
            if (category != null) g.drawString(font, category.title(), x + (PAGE_W - font.width(category.title())) / 2, y, HEADING, false);
            Component text = category == null ? Component.translatable("grimoire.ancientarcana.hint") : category.description();
            int line = category == null ? y : y + 12;
            for (FormattedCharSequence part : font.split(text, PAGE_W)) {
                if (line + 9 > y + height) break;
                g.drawString(font, part, x + (PAGE_W - font.width(part)) / 2, line, category == null ? FADED : INK, false);
                line += 9;
            }
        }
    }

    private final class SearchBox extends Block {
        SearchBox() { super(16); }

        @Override void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
            g.fill(x, y, x + PAGE_W, y + 14, 0xFFA8722F);
            g.fill(x + 1, y + 1, x + PAGE_W - 1, y + 13, 0xFF2A1238);
            search.setY(y + 3);
            search.render(g, mouseX, mouseY, 0);
            if (query.isEmpty()) g.drawString(font, search.getMessage(), x + 8, y + 3, 0xFF8F7AA6, false);
        }
    }

    // ------------------------------------------------------------------ drawing

    private static boolean over(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void sprite(GuiGraphics g, int x, int y, int u, int v, int w, int h) { g.blit(TEXTURE, x, y, w, h, u, v, w, h, 512, 256); }

    private static void icon(GuiGraphics g, Icon icon, int x, int y, int size) {
        if (icon.spell() != null) {
            g.blit(icon.spell().icon(), x, y, size, size, 0, 0, 32, 32, 32, 32);
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16f, size / 16f, 1);
        g.renderFakeItem(icon.stack(), 0, 0);
        g.pose().popPose();
    }

    private void slot(GuiGraphics g, ItemStack stack, int x, int y, int mouseX, int mouseY) {
        g.fill(x, y, x + 18, y + 18, 0x40805030);
        if (stack.isEmpty()) return;
        g.renderItem(stack, x + 1, y + 1);
        g.renderItemDecorations(font, stack, x + 1, y + 1);
        if (over(mouseX, mouseY, x, y, 18, 18)) tooltipItem = stack;
    }

    private FormattedCharSequence fit(Component text, int width) {
        if (font.width(text) <= width) return text.getVisualOrderText();
        return Component.literal(font.substrByWidth(text, width - font.width("...")).getString() + "...").getVisualOrderText();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        tooltip = List.of();
        tooltipItem = ItemStack.EMPTY;
        sprite(g, left, top, 0, 0, W, H);
        for (int side = 0; side < 2; side++) {
            int index = view.spread * 2 + side;
            if (index >= pages.size()) continue;
            int x = pageX(side), y = top + PAGE_Y;
            for (Block block : pages.get(index)) {
                block.draw(g, x, y, mouseX, mouseY);
                y += block.height;
            }
            if (pages.size() > 2) {
                String number = Integer.toString(index + 1);
                g.drawString(font, number, x + (PAGE_W - font.width(number)) / 2, top + H - 23, FADED, false);
            }
        }
        if (view.spread == 0) {
            sprite(g, left - 8, top + 12, 0, 200, 152, 28);
            g.drawString(font, fit(ribbonTitle, 124), left + 12, top + 16, 0xFFFFD24A, false);
            g.drawString(font, fit(ribbonSubtitle, 118), left + 18, top + 25, 0xFFC9A6EE, false);
        }
        if (canTurn(-1)) button(g, 0, mouseX, mouseY, "gui.ancientarcana.previous");
        if (canTurn(1)) button(g, 1, mouseX, mouseY, "gui.ancientarcana.next");
        if (!view.target.equals(HOME)) button(g, 2, mouseX, mouseY, "gui.back");
        if (!tooltipItem.isEmpty()) g.renderTooltip(font, tooltipItem, mouseX, mouseY);
        else if (!tooltip.isEmpty()) g.renderComponentTooltip(font, tooltip, mouseX, mouseY);
    }

    private int pageX(int side) { return left + (side == 0 ? LEFT_PAGE : RIGHT_PAGE); }

    /** 0: previous pages, 1: next pages, 2: back, over the spine. */
    private int buttonX(int button) { return left + new int[]{30, W - 48, W / 2 - 11}[button]; }

    private boolean overButton(int button, double mx, double my) { return over(mx, my, buttonX(button), top + H - 26, 22, 14); }

    private void button(GuiGraphics g, int button, int mouseX, int mouseY, String name) {
        boolean hover = overButton(button, mouseX, mouseY);
        if (button == 2) sprite(g, buttonX(button), top + H - 26, hover ? 304 : 280, 226, 22, 14);
        else sprite(g, buttonX(button) + 2, top + H - 24, button == 0 ? 300 : 280, hover ? 212 : 200, 18, 10);
        if (hover) tooltip = List.of(Component.translatable(name));
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT || button == GLFW.GLFW_MOUSE_BUTTON_4) {
            back();
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseClicked(mx, my, button);
        if (overButton(0, mx, my) && canTurn(-1)) turn(-1);
        else if (overButton(1, mx, my) && canTurn(1)) turn(1);
        else if (overButton(2, mx, my) && !view.target.equals(HOME)) back();
        else {
            for (int side = 0; side < 2; side++) {
                int index = view.spread * 2 + side;
                if (index >= pages.size()) continue;
                int y = top + PAGE_Y;
                for (Block block : pages.get(index)) {
                    String target = block.click(pageX(side), y, mx, my);
                    if (GHOST.equals(target)) {
                        project();
                        return true;
                    }
                    if (target != null) {
                        open(target);
                        return true;
                    }
                    y += block.height;
                }
            }
            if (search.isVisible()) search.mouseClicked(mx, my, button); // moves the caret; the box never loses focus
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        turn(delta > 0 ? -1 : 1);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) return super.keyPressed(key, scan, modifiers);
        if (key == GLFW.GLFW_KEY_PAGE_UP) turn(-1);
        else if (key == GLFW.GLFW_KEY_PAGE_DOWN) turn(1);
        else if (search.isVisible()) return search.keyPressed(key, scan, modifiers) || search.canConsumeInput();
        else if (minecraft != null && minecraft.options.keyInventory.matches(key, scan)) onClose();
        else if (key == GLFW.GLFW_KEY_LEFT) turn(-1);
        else if (key == GLFW.GLFW_KEY_RIGHT) turn(1);
        else if (key == GLFW.GLFW_KEY_BACKSPACE) back();
        else return super.keyPressed(key, scan, modifiers);
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
}
