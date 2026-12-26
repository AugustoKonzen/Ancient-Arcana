package com.ancientarcana.worldgen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.SarcophagusBlock;
import com.ancientarcana.block.SoulBrazierBlock;
import com.ancientarcana.entity.AncientLich;
import com.ancientarcana.magic.Ground;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The encounter of each Forgotten Crypt of a dimension. It is kept apart from the sarcophagus, by its original place, so that
 * breaking, moving or unloading the block never repeats or loses anything. The file belongs to its dimension.
 */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID)
public final class CryptData extends SavedData {
    public static final int AWAKENING_TICKS = 100, RITUAL_TICKS = 120, REST_TICKS = 600;
    /** How long an offering waits for room before it is given back. */
    private static final int PATIENCE = 200, RETRY = 20, SEARCH = 9;
    private static final String NAME = "ancientarcana_crypts";

    public enum State { DORMANT, AWAKENING, ACTIVE, DEFEATED, RESUMMONING }

    /** Why the sarcophagus does not answer. */
    public enum Refusal { NOT_LINKED, BOSS_ALIVE, RITUAL, RESTING }

    /** One encounter. The origin of its crypt identifies it. */
    public static final class Crypt {
        private final BlockPos origin, sarcophagus;
        private final List<BlockPos> braziers;
        private State state = State.DORMANT;
        @Nullable private UUID boss;
        /** Ticks since the ritual began. */
        private int ritual;
        private long restUntil;

        private Crypt(CryptLayout layout) {
            origin = layout.origin();
            sarcophagus = layout.sarcophagus();
            braziers = layout.braziers();
        }

        private Crypt(CompoundTag tag) {
            origin = NbtUtils.readBlockPos(tag.getCompound("Origin"));
            sarcophagus = NbtUtils.readBlockPos(tag.getCompound("Sarcophagus"));
            braziers = Arrays.stream(tag.getLongArray("Braziers")).mapToObj(BlockPos::of).toList();
            state = State.values()[Math.floorMod(tag.getInt("State"), State.values().length)];
            if (tag.hasUUID("Boss")) boss = tag.getUUID("Boss");
            ritual = tag.getInt("Ritual");
            restUntil = tag.getLong("RestUntil");
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.put("Origin", NbtUtils.writeBlockPos(origin));
            tag.put("Sarcophagus", NbtUtils.writeBlockPos(sarcophagus));
            tag.put("Braziers", new LongArrayTag(braziers.stream().mapToLong(BlockPos::asLong).toArray()));
            tag.putInt("State", state.ordinal());
            if (boss != null) tag.putUUID("Boss", boss);
            tag.putInt("Ritual", ritual);
            tag.putLong("RestUntil", restUntil);
            return tag;
        }

        public State state() { return state; }
        @Nullable public UUID boss() { return boss; }
    }

    private final Map<BlockPos, Crypt> crypts = new LinkedHashMap<>();
    /** Liches dead a moment ago, and until when their servants could still be around, perhaps in chunks not loaded. */
    private final Map<UUID, Long> fallen = new HashMap<>();

    public static CryptData get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(CryptData::load, CryptData::new, NAME); }

    public static CryptData load(CompoundTag tag) {
        CryptData data = new CryptData();
        for (Tag entry : tag.getList("Crypts", Tag.TAG_COMPOUND)) {
            Crypt crypt = new Crypt((CompoundTag) entry);
            data.crypts.put(crypt.origin, crypt);
        }
        for (Tag entry : tag.getList("Fallen", Tag.TAG_COMPOUND)) data.fallen.put(((CompoundTag) entry).getUUID("Lich"), ((CompoundTag) entry).getLong("Until"));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag(), dead = new ListTag();
        crypts.values().forEach(c -> list.add(c.save()));
        fallen.forEach((lich, until) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Lich", lich);
            entry.putLong("Until", until);
            dead.add(entry);
        });
        tag.put("Crypts", list);
        tag.put("Fallen", dead);
        return tag;
    }

    /** Called whenever the sarcophagus is loaded; only the first time matters. */
    public void register(CryptLayout layout) {
        if (crypts.putIfAbsent(layout.origin(), new Crypt(layout)) == null) setDirty();
    }

    /** For the tests, which build and demolish. */
    public void forget(BlockPos origin) {
        if (crypts.remove(origin) != null) setDirty();
    }

    @Nullable
    public Crypt bySarcophagus(BlockPos pos) { return crypts.values().stream().filter(c -> c.sarcophagus.equals(pos)).findFirst().orElse(null); }

    // ------------------------------------------------------------------ sarcophagus

    /** Null when it is asleep, or when it would take an offering. An unloaded lich is still alive: only its death frees the sarcophagus. */
    @Nullable
    public Refusal refusal(ServerLevel level, BlockPos pos) {
        Crypt crypt = bySarcophagus(pos);
        if (crypt == null) return Refusal.NOT_LINKED;
        return switch (crypt.state) {
            case DORMANT -> null;
            case AWAKENING, RESUMMONING -> Refusal.RITUAL;
            case ACTIVE -> Refusal.BOSS_ALIVE;
            case DEFEATED -> level.getGameTime() < crypt.restUntil ? Refusal.RESTING : null;
        };
    }

    /** The first time, for nothing. @return whether it began now */
    public boolean awaken(ServerLevel level, BlockPos pos) {
        Crypt crypt = bySarcophagus(pos);
        if (crypt == null || crypt.state != State.DORMANT) return false;
        begin(level, crypt, State.AWAKENING);
        return true;
    }

    /** The caller takes the offering only if this accepts it. */
    public boolean startRitual(ServerLevel level, BlockPos pos) {
        Crypt crypt = bySarcophagus(pos);
        if (crypt == null || crypt.state != State.DEFEATED || refusal(level, pos) != null) return false;
        begin(level, crypt, State.RESUMMONING);
        SarcophagusBlock.setOpen(level, pos, false);
        return true;
    }

    private void begin(ServerLevel level, Crypt crypt, State state) {
        crypt.state = state;
        crypt.ritual = 0;
        setDirty();
        SpellFx.sound(level, Vec3.atCenterOf(crypt.sarcophagus), SoundEvents.WARDEN_EMERGE, 1, 0.6f);
    }

    /** Put back in its place it shows what happened to it. */
    public void sarcophagusPlaced(ServerLevel level, BlockPos pos) {
        Crypt crypt = bySarcophagus(pos);
        if (crypt != null && (crypt.state == State.ACTIVE || crypt.state == State.DEFEATED)) SarcophagusBlock.setOpen(level, pos, true);
    }

    /** Broken before its time it wakes the lich all the same; broken during a ritual it gives the offering back. */
    public void sarcophagusRemoved(ServerLevel level, BlockPos pos) {
        Crypt crypt = bySarcophagus(pos);
        if (crypt == null) return;
        if (crypt.state == State.DORMANT) awaken(level, pos);
        else if (crypt.state == State.RESUMMONING) refund(level, crypt);
    }

    private void refund(ServerLevel level, Crypt crypt) {
        crypt.state = State.DEFEATED;
        crypt.ritual = 0;
        setDirty();
        Block.popResource(level, crypt.sarcophagus, new ItemStack(ModItems.NECROTIC_OFFERING.get()));
    }

    // ------------------------------------------------------------------ rituals

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        CryptData data = get(level);
        for (Crypt crypt : data.crypts.values()) data.tick(level, crypt);
        if (data.fallen.values().removeIf(until -> until < level.getGameTime())) data.setDirty();
    }

    /** The sarcophagus itself may be gone; its chunk must be there. */
    private void tick(ServerLevel level, Crypt crypt) {
        if (crypt.state != State.AWAKENING && crypt.state != State.RESUMMONING || !level.isPositionEntityTicking(crypt.sarcophagus)) return;
        boolean first = crypt.state == State.AWAKENING;
        int length = first ? AWAKENING_TICKS : RITUAL_TICKS, passed = ++crypt.ritual;
        setDirty();
        if (passed <= length) effects(level, crypt, passed, length);
        if (passed == length - 25) SarcophagusBlock.setOpen(level, crypt.sarcophagus, true);
        if (passed < length || (passed - length) % RETRY != 0 || summon(level, crypt)) return;
        // Without room the first encounter waits; an offering does not wait forever.
        if (!first && passed >= length + PATIENCE) refund(level, crypt);
    }

    private static void effects(ServerLevel level, Crypt crypt, int passed, int length) {
        Vec3 center = Vec3.atBottomCenterOf(crypt.sarcophagus).add(0, 1, 0);
        double left = 1 - (double) passed / length;
        if (passed % 2 == 0) for (int i = 0; i < 6; i++) {
            double angle = Math.PI * 2 * i / 6 - passed * 0.07;
            level.sendParticles(i % 2 == 0 ? ParticleTypes.SOUL : ParticleTypes.WITCH, center.x + Math.cos(angle) * 9 * left, center.y + 3 * left, center.z + Math.sin(angle) * 9 * left, 1, 0, 0, 0, 0);
        }
        if (passed % 20 == 0) SpellFx.sound(level, center, SoundEvents.WARDEN_HEARTBEAT, 2, 0.5f + 0.5f * passed / length);
        if (passed % 30 == 0) SpellFx.sound(level, center, SoundEvents.GRINDSTONE_USE, 1, 0.5f);
        // The fires around it, one after another. Whatever players did to them stays.
        if (passed % 8 == 0 && passed / 8 <= crypt.braziers.size()) {
            BlockPos pos = crypt.braziers.get(passed / 8 - 1);
            if (level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())) == null) return;
            BlockState state = level.getBlockState(pos);
            if (!state.is(ModBlocks.SOUL_BRAZIER.get()) || state.getValue(SoulBrazierBlock.LIT)) return;
            level.setBlockAndUpdate(pos, state.setValue(SoulBrazierBlock.LIT, true));
            SpellFx.sound(level, Vec3.atCenterOf(pos), SoundEvents.FIRECHARGE_USE, 0.8f, 0.6f);
        }
    }

    private boolean summon(ServerLevel level, Crypt crypt) {
        Vec3 spot = Ground.free(level, ModEntities.ANCIENT_LICH.get(), crypt.sarcophagus, SEARCH, false);
        AncientLich boss = spot == null ? null : ModEntities.ANCIENT_LICH.get().create(level);
        if (boss == null) return false;
        boss.moveTo(spot.x, spot.y, spot.z, level.random.nextInt(360), 0);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(crypt.sarcophagus), MobSpawnType.STRUCTURE, null, null);
        boss.setCrypt(crypt.origin);
        if (!level.addFreshEntity(boss)) return false;
        crypt.boss = boss.getUUID();
        crypt.state = State.ACTIVE;
        crypt.ritual = 0;
        setDirty();
        SpellFx.around(level, ParticleTypes.SCULK_SOUL, boss, 60, 0.1);
        SpellFx.sound(level, boss.position(), SoundEvents.WITHER_SPAWN, 1, 0.7f);
        return true;
    }

    // ------------------------------------------------------------------ death

    /** The lich died, wherever that was. */
    public void bossGone(ServerLevel level, @Nullable BlockPos origin, UUID boss) {
        fallen.put(boss, level.getGameTime() + AncientLich.SERVANT_TICKS);
        setDirty();
        Crypt crypt = origin == null ? null : crypts.get(origin);
        if (crypt == null || !boss.equals(crypt.boss)) return;
        crypt.boss = null;
        crypt.state = State.DEFEATED;
        crypt.restUntil = level.getGameTime() + REST_TICKS;
    }

    public boolean isFallen(UUID boss) { return fallen.containsKey(boss); }
}
