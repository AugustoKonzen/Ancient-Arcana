package com.ancientarcana.magic;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.Spells;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.*;

/**
 * Magic state of one player. The server copy is authoritative; the client holds a read-only mirror
 * kept up to date by the sync packets.
 */
public final class PlayerMagic {
    /** How many spells may have a key of their own. */
    public static final int QUICK_SLOTS = 3;

    /** An in-progress channeled spell. */
    public static final class Channel {
        public final Spell spell;
        /** What began it: {@link SpellEngine#MAIN} or a Quick Cast slot, and the number the client gave to that press. */
        public final int input, session;
        public int ticks;
        /** Entity id bound by targeted channels, or -1. */
        public int targetId = -1;

        public Channel(Spell spell, int input, int session) {
            this.spell = spell;
            this.input = input;
            this.session = session;
        }
    }

    /** An in-progress Shadow Step. */
    public static final class ShadowDash {
        public final Vec3 from;
        public final Vec3 to;
        public final int duration;
        public int ticks;
        public final int blindnessTicks;
        public final Set<Integer> touched = new HashSet<>();

        public ShadowDash(Vec3 from, Vec3 to, int duration, int blindnessTicks) {
            this.from = from;
            this.to = to;
            this.duration = duration;
            this.blindnessTicks = blindnessTicks;
        }
    }

    // --- persistent
    private double mana = -1; // -1: not initialised yet, filled on the first tick
    private double progression;
    private final Set<ResourceLocation> learned = new LinkedHashSet<>();
    private final Map<ResourceLocation, Integer> cooldowns = new HashMap<>();
    private final Set<String> catalysts = new TreeSet<>();
    @Nullable private ResourceLocation selected;
    /** Spells of the Quick Cast slots; null where there is none. */
    private final ResourceLocation[] quick = new ResourceLocation[QUICK_SLOTS];
    private float shield;
    /** Hearts of the three schools that have been in the hands of the player. */
    private final Set<String> hearts = new TreeSet<>();
    private boolean beyond, ascendance;
    /** What is left of the Ascendant Ward; apart from the golden hearts of the game. */
    private float ward;
    /** Ticks until it begins to grow again. */
    public int wardRest;
    /** Whether the player flies because of the Transcendent Armor, and not because of something else. */
    public boolean flight;

    // --- transient, server only
    @Nullable public Channel channel;
    @Nullable public ShadowDash dash;
    /** The supreme ability being prepared. */
    @Nullable SupremeCasting.Preparation supreme;
    /** Remaining ticks of Wind Leap fall protection. */
    public int fallGuard;
    public int fallGuardAge;
    /** Remaining ticks in which a player thrown by a spell is not suspected of flying. */
    public int flightGrace;
    /** Speed the thrown player is supposed to have, and where they were a tick ago; see Displacement. */
    @Nullable Vec3 flightSpeed;
    @Nullable Vec3 flightFrom;
    double lastSyncedMana = Double.NaN;
    /** Presses of casting keys received since the last tick. */
    int presses;

    // ------------------------------------------------------------------ mana

    public double mana() { return Math.max(0, mana); }
    public boolean isManaUninitialised() { return mana < 0; }
    public void setMana(double value) { this.mana = Math.max(0, value); }

    public double naturalMaxMana() {
        return Math.min(AAConfig.NATURAL_MANA_CAP.get(), AAConfig.BASE_MANA.get() + progression);
    }

    /** Adds natural maximum mana; anything above the natural cap is discarded. */
    public void addProgression(double amount) {
        double room = Math.max(0, AAConfig.NATURAL_MANA_CAP.get() - AAConfig.BASE_MANA.get());
        progression = Math.min(room, progression + Math.max(0, amount));
    }

    public void setProgression(double value) {
        progression = 0;
        addProgression(value);
    }

    // ------------------------------------------------------------------ spells

    public Set<ResourceLocation> learned() { return Collections.unmodifiableSet(learned); }
    public boolean knows(Spell spell) { return learned.contains(spell.id()); }
    /** @return true if the spell was not known before */
    public boolean learn(Spell spell) { return learned.add(spell.id()); }
    public void forgetAll() { learned.clear(); selected = null; Arrays.fill(quick, null); catalysts.clear(); }

    @Nullable public Spell selected() { return Spells.get(selected); }
    public void select(@Nullable Spell spell) { selected = spell == null ? null : spell.id(); }

    /** @return null if the slot is empty, or if its spell no longer exists */
    @Nullable public Spell quick(int slot) { return Spells.get(quick[slot]); }

    /** Null empties the slot. A spell has one slot at most, so it leaves the one it had. */
    public void setQuick(int slot, @Nullable Spell spell) {
        ResourceLocation id = spell == null ? null : spell.id();
        if (id != null) for (int i = 0; i < QUICK_SLOTS; i++) if (id.equals(quick[i])) quick[i] = null;
        quick[slot] = id;
    }

    /** Empties the slots whose spell is gone from the game or, unless every spell is allowed, was never learned. @return true if there were any */
    public boolean dropInvalidQuick(boolean everySpell) {
        boolean dropped = false;
        for (int i = 0; i < QUICK_SLOTS; i++) {
            if (quick[i] == null || quick(i) != null && (everySpell || learned.contains(quick[i]))) continue;
            quick[i] = null;
            dropped = true;
        }
        return dropped;
    }

    public int cooldown(Spell spell) { return cooldown(spell.id()); }
    /** Also of the abilities of weapons, which have identifiers of their own. */
    public int cooldown(ResourceLocation id) { return cooldowns.getOrDefault(id, 0); }

    public void setCooldown(Spell spell, int ticks) { setCooldown(spell.id(), ticks); }

    public void setCooldown(ResourceLocation id, int ticks) {
        if (ticks > 0) cooldowns.put(id, ticks);
        else cooldowns.remove(id);
    }

    public void tickCooldowns() {
        if (cooldowns.isEmpty()) return;
        cooldowns.replaceAll((id, ticks) -> ticks - 1);
        cooldowns.values().removeIf(ticks -> ticks <= 0);
    }

    public Set<String> catalysts() { return catalysts; }

    public float shield() { return shield; }
    public void setShield(float value) { shield = Math.max(0, value); }

    public float ward() { return ward; }
    public void setWard(float value) { ward = Math.max(0, value); }

    // ------------------------------------------------------------------ discoveries

    /** Whether the grimoire tells about what is made from the Heart of the First Arcanist. */
    public boolean knowsAscendance() { return ascendance; }
    /** @return true if it was not known before */
    public boolean discoverAscendance() { return !ascendance && (ascendance = true); }

    /** Whether the grimoire tells about The Arcane Beyond. */
    public boolean knowsBeyond() { return beyond; }
    /** @return true if it was not known before */
    public boolean discoverBeyond() { return !beyond && (beyond = true); }
    /** The third different one reveals The Arcane Beyond. @return true if it just did */
    public boolean discoverHeart(String core) { return hearts.add(core) && hearts.size() >= 3 && discoverBeyond(); }

    // ------------------------------------------------------------------ persistence

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("Mana", mana);
        tag.putDouble("Progression", progression);
        ListTag spells = new ListTag();
        learned.forEach(id -> spells.add(StringTag.valueOf(id.toString())));
        tag.put("Learned", spells);
        CompoundTag cds = new CompoundTag();
        cooldowns.forEach((id, ticks) -> cds.putInt(id.toString(), ticks));
        tag.put("Cooldowns", cds);
        ListTag heads = new ListTag();
        catalysts.forEach(c -> heads.add(StringTag.valueOf(c)));
        tag.put("Catalysts", heads);
        if (selected != null) tag.putString("Selected", selected.toString());
        ListTag slots = new ListTag();
        for (ResourceLocation id : quick) slots.add(StringTag.valueOf(id == null ? "" : id.toString()));
        tag.put("QuickCast", slots);
        tag.putFloat("Shield", shield);
        ListTag found = new ListTag();
        hearts.forEach(h -> found.add(StringTag.valueOf(h)));
        tag.put("Hearts", found);
        tag.putBoolean("Beyond", beyond);
        tag.putBoolean("Ascendance", ascendance);
        tag.putFloat("Ward", ward);
        tag.putInt("WardRest", wardRest);
        tag.putBoolean("Flight", flight);
        return tag;
    }

    public void load(CompoundTag tag) {
        mana = tag.contains("Mana") ? tag.getDouble("Mana") : -1;
        progression = Math.max(0, tag.getDouble("Progression"));
        learned.clear();
        for (Tag entry : tag.getList("Learned", Tag.TAG_STRING)) {
            ResourceLocation id = ResourceLocation.tryParse(entry.getAsString());
            if (id != null) learned.add(id);
        }
        cooldowns.clear();
        CompoundTag cds = tag.getCompound("Cooldowns");
        for (String key : cds.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null) cooldowns.put(id, cds.getInt(key));
        }
        catalysts.clear();
        for (Tag entry : tag.getList("Catalysts", Tag.TAG_STRING)) catalysts.add(entry.getAsString());
        selected = tag.contains("Selected") ? ResourceLocation.tryParse(tag.getString("Selected")) : null;
        ListTag slots = tag.getList("QuickCast", Tag.TAG_STRING);
        for (int i = 0; i < QUICK_SLOTS; i++) quick[i] = slots.getString(i).isEmpty() ? null : ResourceLocation.tryParse(slots.getString(i));
        shield = tag.getFloat("Shield");
        hearts.clear();
        for (Tag entry : tag.getList("Hearts", Tag.TAG_STRING)) hearts.add(entry.getAsString());
        beyond = tag.getBoolean("Beyond");
        ascendance = tag.getBoolean("Ascendance");
        ward = tag.getFloat("Ward");
        wardRest = tag.getInt("WardRest");
        flight = tag.getBoolean("Flight");
    }
}
