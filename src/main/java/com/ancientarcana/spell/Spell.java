package com.ancientarcana.spell;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.config.AAConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.*;

/**
 * Definition and behaviour of a spell. Default numbers are declared through {@link Definition}; at runtime they are
 * always read from the config. The scriptorium, the grimoire and the config file are all generated from this data.
 */
public abstract class Spell {
    private final Definition def;

    protected Spell(Definition def) {
        this.def = def;
    }

    // ------------------------------------------------------------------ behaviour (server side only)

    /** Performs an instant spell. Returning false means nothing happened: no mana is spent and no cooldown starts. */
    public boolean cast(SpellContext ctx) {
        return false;
    }

    /** Called when a channel begins; return false to refuse. */
    public boolean startChannel(SpellContext ctx) {
        return true;
    }

    /**
     * Called every tick of a channel.
     *
     * @param pulse true on the ticks in which mana was paid
     * @return false to end the channel
     */
    public boolean channelTick(SpellContext ctx, int ticks, boolean pulse) {
        return false;
    }

    /** Mana needed for one cast (or one channel pulse), after cost reductions. */
    public double cost(SpellContext ctx) {
        return manaCost() * ctx.costMultiplier();
    }

    /** Extra ticks until the casting is really finished; the cooldown only starts after them. */
    public int completionDelay(SpellContext ctx) {
        return 0;
    }

    // ------------------------------------------------------------------ data

    public final ResourceLocation id() { return def.id; }
    public final School school() { return def.school; }
    public final Element element() { return def.element; }
    public final boolean isChanneled() { return def.channeled; }
    public final List<ItemStack> ingredients() { return Collections.unmodifiableList(def.ingredients); }
    public final List<ResourceLocation> prerequisites() { return Collections.unmodifiableList(def.prerequisites); }
    public final float treeX() { return def.treeX; }
    public final int treeY() { return def.treeY; }

    public final int defaultRequiredMana() { return def.requiredMana; }
    public final double defaultManaCost() { return def.manaCost; }
    public final double defaultCooldown() { return def.cooldown; }
    public final Map<String, Double> defaultParams() { return Collections.unmodifiableMap(def.params); }

    /** Zero for unorthodox spells, which only need their thome. */
    public final int requiredMana() {
        var value = AAConfig.spell(this).requiredMana();
        return value == null ? 0 : value.get();
    }

    public final double manaCost() { return AAConfig.spell(this).manaCost().get(); }
    public final double cooldownSeconds() { return AAConfig.spell(this).cooldownSeconds().get(); }

    public final double param(String key) {
        var value = AAConfig.spell(this).params().get(key);
        if (value == null) throw new IllegalArgumentException("Spell " + id() + " has no parameter " + key);
        return value.get();
    }

    public final MutableComponent displayName() {
        return Component.translatable("spell." + id().getNamespace() + "." + id().getPath());
    }

    public final MutableComponent description() {
        return Component.translatable("spell." + id().getNamespace() + "." + id().getPath() + ".desc");
    }

    public final ResourceLocation icon() {
        return ResourceLocation.fromNamespaceAndPath(id().getNamespace(), "textures/spell/" + id().getPath() + ".png");
    }

    /** Maximum mana granted when the spell is learned; depends on how demanding it is. */
    public final int studyBonus() {
        int required = requiredMana();
        if (required < 300) return 5;
        if (required < 500) return 10;
        if (required < 700) return 15;
        if (required < 900) return 20;
        return 25;
    }

    public static Definition define(String path, School school, Element element) {
        return new Definition(AncientArcana.id(path), school, element);
    }

    public static final class Definition {
        private final ResourceLocation id;
        private final School school;
        private final Element element;
        private int requiredMana;
        private double manaCost;
        private double cooldown;
        private boolean channeled;
        private float treeX;
        private int treeY;
        private final List<ItemStack> ingredients = new ArrayList<>();
        private final List<ResourceLocation> prerequisites = new ArrayList<>();
        private final Map<String, Double> params = new LinkedHashMap<>();

        public Definition(ResourceLocation id, School school, Element element) {
            this.id = id;
            this.school = school;
            this.element = element;
        }

        public Definition mana(int requiredMana, double manaCost) {
            this.requiredMana = requiredMana;
            this.manaCost = manaCost;
            return this;
        }

        public Definition cooldown(double seconds) {
            this.cooldown = seconds;
            return this;
        }

        public Definition channeled() {
            this.channeled = true;
            return this;
        }

        /** Position in the skill tree: x in columns (0-4), y in rows (0-3). */
        public Definition tree(float x, int y) {
            this.treeX = x;
            this.treeY = y;
            return this;
        }

        public Definition item(ItemLike item, int count) {
            this.ingredients.add(new ItemStack(item, count));
            return this;
        }

        public Definition requires(String... paths) {
            for (String path : paths) this.prerequisites.add(AncientArcana.id(path));
            return this;
        }

        /** Declares a balance parameter, exposed in the config under the spell's section. */
        public Definition param(String key, double value) {
            this.params.put(key, value);
            return this;
        }
    }
}
