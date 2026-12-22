package com.ancientarcana.spell;

import com.ancientarcana.spell.darkness.*;
import com.ancientarcana.spell.elemental.*;
import com.ancientarcana.spell.light.*;
import com.ancientarcana.spell.unorthodox.*;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.*;

/** Ordered catalogue of spells. To add a spell, write its class and register it in {@link #bootstrap()}. */
public final class Spells {
    private static final Map<ResourceLocation, Spell> BY_ID = new LinkedHashMap<>();

    private Spells() {}

    public static void bootstrap() {
        if (!BY_ID.isEmpty()) return;
        register(new WindGustSpell());
        register(new FireballSpell());
        register(new FrostboltSpell());
        register(new WindLeapSpell());
        register(new FlameWaveSpell());
        register(new FrozenPrisonSpell());
        register(new StoneSpikeSpell());
        register(new LightningStrikeSpell());
        register(new EarthquakeSpell());
        register(new ChainLightningSpell());

        register(new HealingLightSpell());
        register(new PurificationSpell());
        register(new DivineShieldSpell());
        register(new RadiantBeamSpell());
        register(new GuardianAngelSpell());

        register(new CurseSpell());
        register(new LifeDrainSpell());
        register(new ShadowStepSpell());
        register(new SoulHarvestSpell());
        register(new RaiseDeadSpell());

        register(new ChickenmancySpell());
        register(new MinorInconvenienceSpell());
        register(YeetSpell.normal());
        register(new ExchangeSpell());
        register(new SummonAnvilSpell());
        register(new RandomTeleportSpell());
        register(new LevitateSpell());
        register(new FishSpell());
        register(YeetSpell.greater());
    }

    public static void register(Spell spell) {
        if (BY_ID.putIfAbsent(spell.id(), spell) != null) throw new IllegalStateException("Duplicate spell " + spell.id());
    }

    public static Collection<Spell> all() {
        return Collections.unmodifiableCollection(BY_ID.values());
    }

    /** The spells anyone may hear about; leaves out the unorthodox ones. */
    public static List<Spell> taught() {
        return BY_ID.values().stream().filter(s -> s.school() != School.UNORTHODOX).toList();
    }

    public static List<Spell> ofSchool(School school) {
        return BY_ID.values().stream().filter(s -> s.school() == school).toList();
    }

    @Nullable
    public static Spell get(@Nullable ResourceLocation id) {
        return id == null ? null : BY_ID.get(id);
    }
}
