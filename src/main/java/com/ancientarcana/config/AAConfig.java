package com.ancientarcana.config;

import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.Spells;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Every balance number of the mod lives here. It is a SERVER config: the server is authoritative and
 * Forge synchronises the values to connected clients, so tooltips and the grimoire always match the real rules.
 */
public final class AAConfig {
    /** Per-spell values generated from the spell definitions. */
    public record SpellValues(ForgeConfigSpec.IntValue requiredMana, ForgeConfigSpec.DoubleValue manaCost,
                              ForgeConfigSpec.DoubleValue cooldownSeconds,
                              Map<String, ForgeConfigSpec.DoubleValue> params) {}

    private static final Map<Spell, SpellValues> SPELLS = new HashMap<>();
    private static final Map<String, ForgeConfigSpec.DoubleValue> ENCHANTS = new LinkedHashMap<>();

    public static ForgeConfigSpec.IntValue BASE_MANA;
    public static ForgeConfigSpec.IntValue NATURAL_MANA_CAP;
    public static ForgeConfigSpec.DoubleValue REGEN_FLAT;
    public static ForgeConfigSpec.DoubleValue REGEN_PERCENT;
    public static ForgeConfigSpec.DoubleValue PRACTICE_RATE;
    public static ForgeConfigSpec.IntValue CHANNEL_INTERVAL;
    public static ForgeConfigSpec.DoubleValue GLOVE_POWER;
    public static ForgeConfigSpec.DoubleValue GLOVE_RANGE;
    public static ForgeConfigSpec.BooleanValue CATALYST_EACH_CAST;

    private AAConfig() {}

    public static ForgeConfigSpec buildSpec() {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("mana");
        BASE_MANA = b.comment("Maximum mana every player starts with.").defineInRange("base", 100, 1, 100000);
        NATURAL_MANA_CAP = b.comment("Natural maximum mana cap (practice + study).").defineInRange("natural_cap", 1000, 1, 100000);
        REGEN_FLAT = b.comment("Mana regenerated per second.").defineInRange("regen_per_second", 2.0, 0, 10000);
        REGEN_PERCENT = b.comment("Additional mana per second, as a fraction of total maximum mana.").defineInRange("regen_fraction_of_max", 0.005, 0, 1);
        PRACTICE_RATE = b.comment("Maximum mana gained for each point of mana actually spent on spells.").defineInRange("practice_rate", 0.02, 0, 100);
        b.pop();

        b.push("casting");
        CHANNEL_INTERVAL = b.comment("Ticks between mana payments of channeled spells (5 = 0.25s).").defineInRange("channel_interval_ticks", 5, 1, 200);
        GLOVE_POWER = b.comment("Power multiplier while casting with the Ancient Spell Glove.").defineInRange("glove_power_multiplier", 1.25, 0, 100);
        GLOVE_RANGE = b.comment("Range multiplier while casting with the Ancient Spell Glove.").defineInRange("glove_range_multiplier", 1.25, 0, 100);
        CATALYST_EACH_CAST = b.comment("If true, Raise Dead forgets its head catalysts after every cast and needs new ones.",
                "If false, one head of each type permanently enables that creature.").define("raise_dead_catalyst_each_cast", false);
        b.pop();

        b.comment("Bonus granted by each enchantment level (0.2 = 20%). max_mana is an absolute amount.").push("enchantments");
        enchant(b, "mana_regen", 0.33);
        enchant(b, "max_mana", 25);
        enchant(b, "elemental_power", 0.10);
        enchant(b, "fire_power", 0.20);
        enchant(b, "earth_power", 0.20);
        enchant(b, "air_power", 0.20);
        enchant(b, "electric_power", 0.20);
        enchant(b, "ice_power", 0.20);
        enchant(b, "light_power", 0.35);
        enchant(b, "darkness_power", 0.35);
        enchant(b, "ancient_power", 0.05);
        enchant(b, "cooldown_reduction", 0.05);
        b.pop();

        b.push("spells");
        for (Spell spell : Spells.all()) {
            b.push(spell.id().getPath());
            var required = b.defineInRange("required_max_mana", spell.defaultRequiredMana(), 0, 100000);
            var cost = b.defineInRange("mana_cost", spell.defaultManaCost(), 0, 100000);
            var cooldown = b.defineInRange("cooldown_seconds", spell.defaultCooldown(), 0, 100000);
            Map<String, ForgeConfigSpec.DoubleValue> params = new HashMap<>();
            spell.defaultParams().forEach((key, value) -> params.put(key, b.defineInRange(key, value, 0, 100000)));
            SPELLS.put(spell, new SpellValues(required, cost, cooldown, params));
            b.pop();
        }
        b.pop();
        return b.build();
    }

    private static void enchant(ForgeConfigSpec.Builder b, String name, double value) {
        ENCHANTS.put(name, b.defineInRange(name, value, 0, 100000));
    }

    public static SpellValues spell(Spell spell) {
        return SPELLS.get(spell);
    }

    public static double enchantPerLevel(String name) {
        return ENCHANTS.get(name).get();
    }
}
