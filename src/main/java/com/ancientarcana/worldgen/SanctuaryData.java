package com.ancientarcana.worldgen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.RadiantRuneBlock;
import com.ancientarcana.entity.FallenArchangel;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import java.util.*;

/**
 * What has happened in each Ruined Sanctuary of a dimension. The exact places of its parts are written down when the first of them
 * is loaded, so that nothing is ever looked for among nearby blocks.
 */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID)
public final class SanctuaryData extends SavedData {
    public static final int RITUAL_TICKS = 120, REST_TICKS = 600;
    private static final String NAME = "ancientarcana_sanctuaries";
    private static final int CHECK_INTERVAL = 10;

    /** One building. Its origin identifies it. */
    public static final class Sanctuary {
        private final BlockPos origin, bell, altar, throne;
        private final List<BlockPos> gate, runes;
        private boolean gateOpened, bossSpawned, altarLost;
        /** Changes still to be made in chunks that are not loaded. */
        private final Set<BlockPos> pending = new LinkedHashSet<>();
        @Nullable private UUID boss;
        private long restUntil;
        private int ritual;

        private Sanctuary(SanctuaryLayout layout) {
            origin = layout.origin();
            bell = layout.bell();
            altar = layout.altar();
            throne = layout.throne();
            gate = layout.gate();
            runes = layout.runes();
        }

        private Sanctuary(CompoundTag tag) {
            origin = NbtUtils.readBlockPos(tag.getCompound("Origin"));
            bell = NbtUtils.readBlockPos(tag.getCompound("Bell"));
            altar = NbtUtils.readBlockPos(tag.getCompound("Altar"));
            throne = NbtUtils.readBlockPos(tag.getCompound("Throne"));
            gate = read(tag, "Gate");
            runes = read(tag, "Runes");
            pending.addAll(read(tag, "Pending"));
            gateOpened = tag.getBoolean("GateOpened");
            bossSpawned = tag.getBoolean("BossSpawned");
            altarLost = tag.getBoolean("AltarLost");
            if (tag.hasUUID("Boss")) boss = tag.getUUID("Boss");
            restUntil = tag.getLong("RestUntil");
            ritual = tag.getInt("Ritual");
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.put("Origin", NbtUtils.writeBlockPos(origin));
            tag.put("Bell", NbtUtils.writeBlockPos(bell));
            tag.put("Altar", NbtUtils.writeBlockPos(altar));
            tag.put("Throne", NbtUtils.writeBlockPos(throne));
            write(tag, "Gate", gate);
            write(tag, "Runes", runes);
            write(tag, "Pending", pending);
            tag.putBoolean("GateOpened", gateOpened);
            tag.putBoolean("BossSpawned", bossSpawned);
            tag.putBoolean("AltarLost", altarLost);
            if (boss != null) tag.putUUID("Boss", boss);
            tag.putLong("RestUntil", restUntil);
            tag.putInt("Ritual", ritual);
            return tag;
        }

        private static List<BlockPos> read(CompoundTag tag, String key) { return Arrays.stream(tag.getLongArray(key)).mapToObj(BlockPos::of).toList(); }
        private static void write(CompoundTag tag, String key, Collection<BlockPos> blocks) { tag.put(key, new LongArrayTag(blocks.stream().mapToLong(BlockPos::asLong).toArray())); }

        public BlockPos origin() { return origin; }
        public boolean isGateOpened() { return gateOpened; }
        public boolean isRitualActive() { return ritual > 0; }
        @Nullable public UUID boss() { return boss; }
        public int pendingBlocks() { return pending.size(); }
    }

    /** Why an offering is refused. */
    public enum Refusal { NOT_LINKED, BOSS_ALIVE, RITUAL, RESTING }

    private final Map<BlockPos, Sanctuary> sanctuaries = new LinkedHashMap<>();

    public static SanctuaryData get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(SanctuaryData::load, SanctuaryData::new, NAME); }

    public static SanctuaryData load(CompoundTag tag) {
        SanctuaryData data = new SanctuaryData();
        for (Tag entry : tag.getList("Sanctuaries", Tag.TAG_COMPOUND)) {
            Sanctuary sanctuary = new Sanctuary((CompoundTag) entry);
            data.sanctuaries.put(sanctuary.origin, sanctuary);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        sanctuaries.values().forEach(s -> list.add(s.save()));
        tag.put("Sanctuaries", list);
        return tag;
    }

    /** Called by the bell and by the altar whenever they are loaded; only the first time matters. */
    public void register(SanctuaryLayout layout) {
        if (sanctuaries.putIfAbsent(layout.origin(), new Sanctuary(layout)) == null) setDirty();
    }

    /** For the tests, which build and demolish. */
    public void forget(BlockPos origin) {
        if (sanctuaries.remove(origin) != null) setDirty();
    }

    @Nullable public Sanctuary byBell(BlockPos pos) { return find(s -> s.bell.equals(pos)); }
    @Nullable public Sanctuary byAltar(BlockPos pos) { return find(s -> s.altar.equals(pos)); }

    @Nullable
    private Sanctuary find(java.util.function.Predicate<Sanctuary> filter) { return sanctuaries.values().stream().filter(filter).findFirst().orElse(null); }

    // ------------------------------------------------------------------ the bell and the door

    /** @return whether the passage opened now; ringing again, or a bell that belongs nowhere, changes nothing */
    public boolean ring(ServerLevel level, BlockPos bell) {
        Sanctuary sanctuary = byBell(bell);
        if (sanctuary == null || sanctuary.gateOpened) return false;
        sanctuary.gateOpened = true;
        sanctuary.pending.addAll(sanctuary.gate);
        sanctuary.pending.addAll(sanctuary.runes);
        setDirty();
        Vec3 door = Vec3.atCenterOf(sanctuary.origin.above(4));
        level.sendParticles(ParticleTypes.END_ROD, door.x, door.y, door.z, 200, 5, 4, 5, 0.08);
        SpellFx.sound(level, door, SoundEvents.BELL_RESONATE, 4, 0.5f);
        update(level, sanctuary);
        return true;
    }

    /** Makes the changes due in the chunks that are loaded; the others wait. */
    private void update(ServerLevel level, Sanctuary sanctuary) {
        for (Iterator<BlockPos> it = sanctuary.pending.iterator(); it.hasNext(); ) {
            BlockPos pos = it.next();
            if (!isLoaded(level, pos)) continue;
            it.remove();
            setDirty();
            BlockState state = level.getBlockState(pos);
            // Whatever players mined or built there since stays as it is.
            if (state.is(ModBlocks.SANCTUM_GATE.get()) && sanctuary.gate.contains(pos)) {
                level.removeBlock(pos, false);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.05);
            } else if (state.is(ModBlocks.RADIANT_RUNE.get()) && sanctuary.runes.contains(pos)) {
                level.setBlockAndUpdate(pos, state.setValue(RadiantRuneBlock.LIT, true));
                level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 12, 0.3, 0.6, 0.3, 0.03);
            }
        }
        if (sanctuary.altarLost && isLoaded(level, sanctuary.altar)) {
            sanctuary.altarLost = false;
            setDirty();
            if (!level.getBlockState(sanctuary.altar).is(ModBlocks.RADIANT_ALTAR.get())) {
                level.destroyBlock(sanctuary.altar, true);
                level.setBlockAndUpdate(sanctuary.altar, ModBlocks.RADIANT_ALTAR.get().defaultBlockState());
                SpellFx.sound(level, Vec3.atCenterOf(sanctuary.altar), SoundEvents.BEACON_ACTIVATE, 1.5f, 0.8f);
            }
        }
    }

    private static boolean isLoaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())) != null;
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || level.getGameTime() % CHECK_INTERVAL != 0) return;
        SanctuaryData data = get(level);
        for (Sanctuary s : data.sanctuaries.values()) if (s.altarLost || !s.pending.isEmpty()) data.update(level, s);
    }

    // ------------------------------------------------------------------ the boss and the altar

    /** Runs while the altar is near a player: the first encounter is prepared here, once, and the ritual advances. */
    public void tickAltar(ServerLevel level, BlockPos pos) {
        Sanctuary sanctuary = byAltar(pos);
        if (sanctuary == null || !isLoaded(level, sanctuary.throne)) return;
        if (!sanctuary.bossSpawned) {
            if (summon(level, sanctuary)) sanctuary.bossSpawned = true;
            return;
        }
        if (sanctuary.ritual <= 0) return;
        setDirty();
        ritualEffects(level, sanctuary);
        if (--sanctuary.ritual > 0) return;
        if (!summon(level, sanctuary)) refund(level, sanctuary);
    }

    private static void ritualEffects(ServerLevel level, Sanctuary sanctuary) {
        int passed = RITUAL_TICKS - sanctuary.ritual;
        double left = (double) sanctuary.ritual / RITUAL_TICKS;
        Vec3 top = Vec3.atBottomCenterOf(sanctuary.altar).add(0, 1.2, 0);
        if (passed % 2 == 0) {
            for (int i = 0; i < 6; i++) {
                double angle = Math.PI * 2 * i / 6 + passed * 0.08;
                level.sendParticles(ParticleTypes.END_ROD, top.x + Math.cos(angle) * 9 * left, top.y + 4 * left, top.z + Math.sin(angle) * 9 * left, 1, 0, 0, 0, 0);
            }
        }
        if (passed % 15 == 0) SpellFx.sound(level, top, SoundEvents.BEACON_POWER_SELECT, 1 + passed / 60f, 0.5f + passed / 120f);
    }

    private boolean summon(ServerLevel level, Sanctuary sanctuary) {
        FallenArchangel boss = ModEntities.FALLEN_ARCHANGEL.get().create(level);
        if (boss == null) return false;
        BlockPos at = sanctuary.throne;
        boss.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextInt(360), 0);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null, null);
        boss.setSanctuary(sanctuary.origin);
        if (!level.addFreshEntity(boss)) return false;
        sanctuary.boss = boss.getUUID();
        setDirty();
        if (sanctuary.bossSpawned) {
            level.sendParticles(ParticleTypes.FLASH, boss.getX(), boss.getY(0.5), boss.getZ(), 3, 0.5, 1, 0.5, 0);
            SpellFx.sound(level, boss.position(), SoundEvents.WITHER_SPAWN, 1, 1.4f);
        }
        return true;
    }

    /** Null when an offering may be made. An unloaded boss is still alive: only its death frees the altar. */
    @Nullable
    public Refusal refusal(ServerLevel level, BlockPos altar) {
        Sanctuary sanctuary = byAltar(altar);
        if (sanctuary == null) return Refusal.NOT_LINKED;
        if (sanctuary.ritual > 0) return Refusal.RITUAL;
        if (sanctuary.boss != null || !sanctuary.bossSpawned) return Refusal.BOSS_ALIVE;
        return level.getGameTime() < sanctuary.restUntil ? Refusal.RESTING : null;
    }

    /** The caller takes the offering only if this accepts it. */
    public boolean startRitual(ServerLevel level, BlockPos altar) {
        if (refusal(level, altar) != null) return false;
        Objects.requireNonNull(byAltar(altar)).ritual = RITUAL_TICKS;
        setDirty();
        return true;
    }

    /** The altar is gone in the middle of the ritual, or nothing answered. */
    public void altarRemoved(ServerLevel level, BlockPos altar) {
        Sanctuary sanctuary = byAltar(altar);
        if (sanctuary != null && sanctuary.ritual > 0) refund(level, sanctuary);
    }

    private void refund(ServerLevel level, Sanctuary sanctuary) {
        sanctuary.ritual = 0;
        setDirty();
        Block.popResource(level, sanctuary.altar, new ItemStack(ModItems.SACRED_OFFERING.get()));
    }

    /** The boss died, wherever that was. */
    public void bossGone(ServerLevel level, BlockPos origin, UUID boss) {
        Sanctuary sanctuary = sanctuaries.get(origin);
        if (sanctuary == null || !boss.equals(sanctuary.boss)) return;
        sanctuary.boss = null;
        sanctuary.restUntil = level.getGameTime() + REST_TICKS;
        // Like the altar of The Primordial, it is there after every victory.
        sanctuary.altarLost = true;
        setDirty();
    }
}
