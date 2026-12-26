package com.ancientarcana.config;

import com.ancientarcana.spell.School;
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
    private static final Map<String, ForgeConfigSpec.DoubleValue> WEAPONS = new LinkedHashMap<>();
    private static final Map<String, ForgeConfigSpec.DoubleValue> ARMOR = new LinkedHashMap<>();

    public static ForgeConfigSpec.IntValue BASE_MANA;
    public static ForgeConfigSpec.IntValue NATURAL_MANA_CAP;
    public static ForgeConfigSpec.DoubleValue REGEN_FLAT;
    public static ForgeConfigSpec.DoubleValue REGEN_PERCENT;
    public static ForgeConfigSpec.DoubleValue PRACTICE_RATE;
    public static ForgeConfigSpec.IntValue CHANNEL_INTERVAL;
    public static ForgeConfigSpec.DoubleValue GLOVE_POWER;
    public static ForgeConfigSpec.DoubleValue GLOVE_RANGE;
    public static ForgeConfigSpec.BooleanValue CATALYST_EACH_CAST;
    public static ForgeConfigSpec.DoubleValue CREATURE_POWER;
    public static ForgeConfigSpec.IntValue BOSS_AFFINITY_SECONDS;
    public static ForgeConfigSpec.DoubleValue LIGHT_CREATURE_POWER;
    public static ForgeConfigSpec.DoubleValue ARCHANGEL_POWER;
    public static ForgeConfigSpec.DoubleValue SANCTUARY_DENSITY;
    public static ForgeConfigSpec.IntValue SANCTUARY_SPAWN_LIMIT;
    public static ForgeConfigSpec.DoubleValue DARK_CREATURE_POWER;
    public static ForgeConfigSpec.DoubleValue LICH_POWER;
    public static ForgeConfigSpec.DoubleValue CRYPT_DENSITY;
    public static ForgeConfigSpec.IntValue CRYPT_SPAWN_LIMIT;

    private static ForgeConfigSpec SPEC;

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
        enchant(b, "decapitation", 0.05);
        b.pop();

        b.comment("Elemental weapons. Base damage and attack speed are fixed attributes of the items.").push("weapons");
        weapon(b, "flamebrand_damage_per_heat", 1);
        weapon(b, "flamebrand_max_heat", 5);
        weapon(b, "flamebrand_burst_damage", 8);
        weapon(b, "frostfang_freeze_seconds", 1.5);
        weapon(b, "gale_edge_dash_speed", 1.3);
        weapon(b, "gale_edge_cooldown_seconds", 3);
        weapon(b, "earthshatter_slam_damage", 10);
        weapon(b, "earthshatter_slam_radius", 4.5);
        weapon(b, "earthshatter_cooldown_seconds", 8);
        weapon(b, "stormcaller_arc_targets", 2);
        weapon(b, "stormcaller_arc_damage", 4);
        weapon(b, "stormcaller_thrust_damage", 9);
        weapon(b, "stormcaller_thrust_range", 9);
        weapon(b, "stormcaller_cooldown_seconds", 5);
        b.comment("Light weapons.").push("light");
        weapon(b, "sunblade_undead_bonus", 0.25);
        ability(b, "solar_nova", 100, 12);
        weapon(b, "solar_nova_radius", 5);
        weapon(b, "solar_nova_damage", 14);
        weapon(b, "solar_nova_healing", 6);
        weapon(b, "aegis_stored_fraction", 0.25);
        weapon(b, "aegis_max_energy", 30);
        ability(b, "radiant_release", 60, 10);
        weapon(b, "radiant_release_min_energy", 5);
        weapon(b, "radiant_release_range", 6);
        weapon(b, "judgement_mark_seconds", 5);
        ability(b, "heavenly_verdict", 150, 15);
        weapon(b, "heavenly_verdict_range", 16);
        weapon(b, "heavenly_verdict_radius", 3);
        weapon(b, "heavenly_verdict_damage", 30);
        weapon(b, "dawncaller_healing_bonus", 0.15);
        ability(b, "sanctuary", 180, 30);
        weapon(b, "sanctuary_radius", 5);
        weapon(b, "sanctuary_seconds", 8);
        weapon(b, "sanctuary_healing", 2);
        weapon(b, "sanctuary_damage_reduction", 0.10);
        b.pop();
        b.comment("Darkness weapons.").push("darkness");
        weapon(b, "soulreaper_health_toll", 0.30);
        weapon(b, "soulreaper_life_steal", 0.15);
        weapon(b, "soulreaper_max_healing", 3);
        ability(b, "soul_cleave", 140, 14);
        weapon(b, "soul_cleave_range", 5);
        weapon(b, "soul_cleave_damage", 24);
        weapon(b, "soul_cleave_life_steal", 0.20);
        weapon(b, "soul_cleave_max_healing", 8);
        weapon(b, "bloodletter_mark_seconds", 5);
        ability(b, "blood_pact", 60, 10);
        weapon(b, "blood_pact_range", 4);
        weapon(b, "blood_pact_damage", 26);
        weapon(b, "blood_pact_life", 4);
        weapon(b, "gravetide_curse_bonus", 0.15);
        ability(b, "grave_command", 110, 12);
        weapon(b, "grave_command_range", 7);
        weapon(b, "grave_command_damage", 18);
        weapon(b, "grave_command_curse_seconds", 6);
        weapon(b, "lich_staff_darkness_power", 0.15);
        ability(b, "grave_legion", 220, 45);
        weapon(b, "grave_legion_count", 3);
        weapon(b, "grave_legion_seconds", 25);
        weapon(b, "grave_legion_health", 20);
        weapon(b, "grave_legion_damage", 6);
        b.pop();
        b.pop();

        b.comment("Elemental Armor. Fractions (0.05 = 5%), except leggings_max_mana. Armor points, toughness, knockback resistance and durability are fixed.").push("elemental_armor");
        armor(b, "elemental_resistance_per_piece", 0.05);
        armor(b, "helmet_elemental_power", 0.05);
        armor(b, "chestplate_elemental_resistance", 0.05);
        armor(b, "leggings_max_mana", 50);
        armor(b, "boots_movement_speed", 0.05);
        armor(b, "boots_fall_damage_reduction", 0.20);
        armor(b, "set_elemental_power", 0.10);
        armor(b, "set_mana_regen", 0.20);
        armor(b, "set_cooldown_recovery", 0.10);
        b.pop();

        b.comment("Seraphic Armor. The same rules as the Elemental Armor, for Light.").push("seraphic_armor");
        armor(b, "seraphic_light_resistance_per_piece", 0.05);
        armor(b, "seraphic_helmet_light_power", 0.05);
        armor(b, "seraphic_chestplate_light_resistance", 0.05);
        armor(b, "seraphic_leggings_max_mana", 50);
        armor(b, "seraphic_boots_movement_speed", 0.05);
        armor(b, "seraphic_boots_fall_damage_reduction", 0.20);
        armor(b, "seraphic_set_light_power", 0.10);
        armor(b, "seraphic_set_mana_regen", 0.20);
        armor(b, "seraphic_set_cooldown_recovery", 0.10);
        b.pop();

        b.comment("Necromancer Armor. The same rules as the Elemental Armor, for Darkness.").push("necromancer_armor");
        armor(b, "necromancer_darkness_resistance_per_piece", 0.05);
        armor(b, "necromancer_helmet_darkness_power", 0.05);
        armor(b, "necromancer_chestplate_darkness_resistance", 0.05);
        armor(b, "necromancer_leggings_max_mana", 50);
        armor(b, "necromancer_boots_movement_speed", 0.05);
        armor(b, "necromancer_boots_fall_damage_reduction", 0.20);
        armor(b, "necromancer_set_darkness_power", 0.10);
        armor(b, "necromancer_set_mana_regen", 0.20);
        armor(b, "necromancer_set_cooldown_recovery", 0.10);
        b.pop();

        b.comment("Creatures of the Elemental Temple.").push("elemental_creatures");
        CREATURE_POWER = b.comment("Multiplies the damage of their projectiles, waves and strikes (not of plain blows).").defineInRange("special_attack_multiplier", 1.0, 0, 100);
        BOSS_AFFINITY_SECONDS = b.comment("Seconds between changes of affinity of The Primordial.").defineInRange("primordial_affinity_seconds", 14, 1, 3600);
        b.pop();

        b.comment("Creatures of the Ruined Sanctuary.").push("light_creatures");
        LIGHT_CREATURE_POWER = b.comment("Multiplies the damage of their projectiles, waves and strikes (not of plain blows).").defineInRange("special_attack_multiplier", 1.0, 0, 100);
        ARCHANGEL_POWER = b.comment("Multiplies every attack of the Fallen Archangel.").defineInRange("fallen_archangel_attack_multiplier", 1.0, 0, 100);
        SANCTUARY_DENSITY = b.comment("First inhabitants of a newly generated sanctuary: 0.5 is half of them, 2 is twice as many. Fractions are chances.").defineInRange("initial_density", 1.0, 0, 5);
        SANCTUARY_SPAWN_LIMIT = b.comment("No more of them appear where this many are already within 24 blocks.").defineInRange("natural_spawn_limit", 6, 0, 100);
        b.pop();

        b.comment("Creatures of the Forgotten Crypt.").push("dark_creatures");
        DARK_CREATURE_POWER = b.comment("Multiplies the damage of their projectiles, waves and strikes (not of plain blows).").defineInRange("special_attack_multiplier", 1.0, 0, 100);
        LICH_POWER = b.comment("Multiplies every attack of the Ancient Lich.").defineInRange("ancient_lich_attack_multiplier", 1.0, 0, 100);
        CRYPT_DENSITY = b.comment("First inhabitants of a newly generated crypt, those hidden in sarcophagi included: 0.5 is half of them, 2 is twice as many. Fractions are chances.").defineInRange("initial_density", 1.0, 0, 5);
        CRYPT_SPAWN_LIMIT = b.comment("No more of them appear where this many are already within 24 blocks.").defineInRange("natural_spawn_limit", 6, 0, 100);
        b.pop();

        b.push("spells");
        for (Spell spell : Spells.all()) {
            b.push(spell.id().getPath());
            var required = spell.school() == School.UNORTHODOX ? null : b.defineInRange("required_max_mana", spell.defaultRequiredMana(), 0, 100000);
            var cost = b.defineInRange("mana_cost", spell.defaultManaCost(), 0, 100000);
            var cooldown = b.defineInRange("cooldown_seconds", spell.defaultCooldown(), 0, 100000);
            Map<String, ForgeConfigSpec.DoubleValue> params = new HashMap<>();
            spell.defaultParams().forEach((key, value) -> params.put(key, b.defineInRange(key, value, 0, 100000)));
            SPELLS.put(spell, new SpellValues(required, cost, cooldown, params));
            b.pop();
        }
        b.pop();
        SPEC = b.build();
        return SPEC;
    }

    private static void enchant(ForgeConfigSpec.Builder b, String name, double value) {
        ENCHANTS.put(name, b.defineInRange(name, value, 0, 100000));
    }

    private static void weapon(ForgeConfigSpec.Builder b, String name, double value) {
        WEAPONS.put(name, b.defineInRange(name, value, 0, 100000));
    }

    /** Active ability of a weapon. */
    private static void ability(ForgeConfigSpec.Builder b, String name, double mana, double cooldown) {
        weapon(b, name + "_mana", mana);
        weapon(b, name + "_cooldown_seconds", cooldown);
    }

    private static void armor(ForgeConfigSpec.Builder b, String name, double value) {
        ARMOR.put(name, b.defineInRange(name, value, 0, 100000));
    }

    /** Safe before any world is loaded, since the attributes and tooltips of items may be asked for at any time. */
    public static double armorValue(String name) {
        ForgeConfigSpec.DoubleValue value = ARMOR.get(name);
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    public static double weaponValue(String name) { return WEAPONS.get(name).get(); }

    /** Safe before any world is loaded, like {@link #armorValue}. */
    public static double weaponOrDefault(String name) {
        ForgeConfigSpec.DoubleValue value = WEAPONS.get(name);
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    /** The same number as text. Item tooltips may be asked for before any world, and so any config, is loaded. */
    public static String weapon(String name) {
        double number = weaponOrDefault(name);
        return number == Math.rint(number) ? Long.toString((long) number) : Double.toString(number);
    }

    public static SpellValues spell(Spell spell) {
        return SPELLS.get(spell);
    }

    public static double enchantPerLevel(String name) {
        return ENCHANTS.get(name).get();
    }
}
