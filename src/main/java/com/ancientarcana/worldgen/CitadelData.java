package com.ancientarcana.worldgen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.ArcaneEcho;
import com.ancientarcana.entity.FirstArcanist;
import com.ancientarcana.entity.SpellVisual;
import com.ancientarcana.magic.Ground;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * The encounter of each Arcane Citadel. It is kept apart from the throne, by the original place of the citadel, so that breaking, moving or
 * unloading the block never repeats or loses anything. The file belongs to its dimension.
 */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID)
public final class CitadelData extends SavedData {
    public static final int RITUAL_TICKS = 200, REST_TICKS = 1200;
    /** How long an offering waits for room before it is given back. */
    private static final int PATIENCE = 200, RETRY = 20, SEARCH = 9;
    private static final String NAME = "ancientarcana_citadels";
    private static final ParticleOptions[] SCHOOLS = {ParticleTypes.FLAME, ParticleTypes.END_ROD, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.WITCH};

    /** VACANT is a new citadel, whose master appears as soon as its place is loaded, once. Order matters: it is saved. */
    public enum State { VACANT, ACTIVE, DEFEATED, RESUMMONING }
    /** Why the throne does not answer. */
    public enum Refusal { NOT_LINKED, BOSS_ALIVE, RITUAL, RESTING }

    /** One encounter. The origin of its citadel identifies it. */
    public static final class Citadel {
        private final BlockPos origin, throne, stand;
        private final float yaw;
        private State state = State.VACANT;
        @Nullable private UUID boss;
        /** Ticks since the ritual began. */
        private int ritual;
        private long restUntil;

        private Citadel(CitadelLayout layout) {
            origin = layout.origin();
            throne = layout.throne();
            stand = layout.stand();
            yaw = layout.throneFacing().toYRot();
        }

        private Citadel(CompoundTag tag) {
            origin = NbtUtils.readBlockPos(tag.getCompound("Origin"));
            throne = NbtUtils.readBlockPos(tag.getCompound("Throne"));
            stand = NbtUtils.readBlockPos(tag.getCompound("Stand"));
            yaw = tag.getFloat("Yaw");
            state = State.values()[Math.floorMod(tag.getInt("State"), State.values().length)];
            if (tag.hasUUID("Boss")) boss = tag.getUUID("Boss");
            ritual = tag.getInt("Ritual");
            restUntil = tag.getLong("RestUntil");
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.put("Origin", NbtUtils.writeBlockPos(origin));
            tag.put("Throne", NbtUtils.writeBlockPos(throne));
            tag.put("Stand", NbtUtils.writeBlockPos(stand));
            tag.putFloat("Yaw", yaw);
            tag.putInt("State", state.ordinal());
            if (boss != null) tag.putUUID("Boss", boss);
            tag.putInt("Ritual", ritual);
            tag.putLong("RestUntil", restUntil);
            return tag;
        }

        public State state() { return state; }
        @Nullable public UUID boss() { return boss; }
    }

    private final Map<BlockPos, Citadel> citadels = new LinkedHashMap<>();
    /** Bosses dead a moment ago, and until when their servants could still be around, perhaps in chunks not loaded. */
    private final Map<UUID, Long> fallen = new HashMap<>();

    public static CitadelData get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(CitadelData::load, CitadelData::new, NAME); }

    public static CitadelData load(CompoundTag tag) {
        CitadelData data = new CitadelData();
        for (Tag entry : tag.getList("Citadels", Tag.TAG_COMPOUND)) {
            Citadel citadel = new Citadel((CompoundTag) entry);
            data.citadels.put(citadel.origin, citadel);
        }
        for (Tag entry : tag.getList("Fallen", Tag.TAG_COMPOUND)) data.fallen.put(((CompoundTag) entry).getUUID("Boss"), ((CompoundTag) entry).getLong("Until"));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag(), dead = new ListTag();
        citadels.values().forEach(c -> list.add(c.save()));
        fallen.forEach((boss, until) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Boss", boss);
            entry.putLong("Until", until);
            dead.add(entry);
        });
        tag.put("Citadels", list);
        tag.put("Fallen", dead);
        return tag;
    }

    /** Called whenever the original throne is loaded; only the first time matters. */
    public void register(CitadelLayout layout) {
        if (citadels.putIfAbsent(layout.origin(), new Citadel(layout)) == null) setDirty();
    }

    /** For the tests, which build and demolish. */
    public void forget(BlockPos origin) {
        if (citadels.remove(origin) != null) setDirty();
    }

    @Nullable
    public Citadel byThrone(BlockPos pos) { return citadels.values().stream().filter(c -> c.throne.equals(pos)).findFirst().orElse(null); }

    // ------------------------------------------------------------------ throne

    /** Null when it would take an offering. An unloaded boss is still alive: only its death frees the throne. */
    @Nullable
    public Refusal refusal(ServerLevel level, BlockPos pos) {
        Citadel citadel = byThrone(pos);
        if (citadel == null) return Refusal.NOT_LINKED;
        return switch (citadel.state) {
            case VACANT, ACTIVE -> Refusal.BOSS_ALIVE;
            case RESUMMONING -> Refusal.RITUAL;
            case DEFEATED -> level.getGameTime() < citadel.restUntil ? Refusal.RESTING : null;
        };
    }

    /** The caller takes the offering only if this accepts it. */
    public boolean startRitual(ServerLevel level, BlockPos pos) {
        Citadel citadel = byThrone(pos);
        if (citadel == null || refusal(level, pos) != null) return false;
        citadel.state = State.RESUMMONING;
        citadel.ritual = 0;
        setDirty();
        SpellFx.sound(level, Vec3.atCenterOf(pos), SoundEvents.WARDEN_EMERGE, 2, 1.3f);
        return true;
    }

    /** Broken during a ritual it gives the offering back. */
    public void throneRemoved(ServerLevel level, BlockPos pos) {
        Citadel citadel = byThrone(pos);
        if (citadel != null && citadel.state == State.RESUMMONING) refund(level, citadel);
    }

    private void refund(ServerLevel level, Citadel citadel) {
        citadel.state = State.DEFEATED;
        citadel.ritual = 0;
        setDirty();
        Block.popResource(level, citadel.throne.above(), new ItemStack(ModItems.ARCANIST_OFFERING.get()));
        SpellFx.sound(level, Vec3.atCenterOf(citadel.throne), SoundEvents.BEACON_DEACTIVATE, 2, 0.6f);
    }

    // ------------------------------------------------------------------ summoning

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        CitadelData data = get(level);
        for (Citadel citadel : data.citadels.values()) data.tick(level, citadel);
        if (data.fallen.values().removeIf(until -> until < level.getGameTime())) data.setDirty();
    }

    /** Nothing is ever loaded for this: it waits for somebody to be there. */
    private void tick(ServerLevel level, Citadel citadel) {
        if (citadel.state != State.VACANT && citadel.state != State.RESUMMONING || !level.isPositionEntityTicking(citadel.throne)) return;
        if (citadel.state == State.VACANT) {
            if (level.getGameTime() % RETRY == 0) summon(level, citadel);
            return;
        }
        int passed = ++citadel.ritual;
        setDirty();
        if (passed <= RITUAL_TICKS) effects(level, citadel, passed);
        if (passed < RITUAL_TICKS || (passed - RITUAL_TICKS) % RETRY != 0 || summon(level, citadel)) return;
        if (passed >= RITUAL_TICKS + PATIENCE) refund(level, citadel);
    }

    private static void effects(ServerLevel level, Citadel citadel, int passed) {
        Vec3 center = Vec3.atBottomCenterOf(citadel.stand);
        double progress = (double) passed / RITUAL_TICKS;
        if (passed == 1) level.addFreshEntity(SpellVisual.arcane(level, center, RITUAL_TICKS, 9, 0xC79BFF));
        if (passed % 2 == 0) for (int i = 0; i < 12; i++) {
            double angle = Math.PI * 2 * i / 12 + passed * 0.06, radius = 10 * (1 - progress) + 0.6;
            level.sendParticles(SCHOOLS[i % SCHOOLS.length], center.x + Math.cos(angle) * radius, center.y + 0.3 + progress * 2 * ((i & 1) + 0.5), center.z + Math.sin(angle) * radius, 1, 0, 0.05, 0, 0);
        }
        if (passed % 10 == 0) SpellFx.line(level, SCHOOLS[passed / 10 % SCHOOLS.length], Vec3.atCenterOf(citadel.throne).add(0, 1, 0), center.add(0, 1.5, 0), 0.3);
        if (passed % 20 == 0) SpellFx.sound(level, center, SoundEvents.WARDEN_HEARTBEAT, 2, (float) (0.6 + progress * 0.8));
        if (passed % 50 == 0) SpellFx.sound(level, center, SoundEvents.BEACON_AMBIENT, 3, 0.6f);
    }

    private boolean summon(ServerLevel level, Citadel citadel) {
        EntityType<FirstArcanist> type = ModEntities.FIRST_ARCANIST.get();
        Vec3 stand = Vec3.atBottomCenterOf(citadel.stand);
        boolean free = level.noCollision(type.getAABB(stand.x, stand.y, stand.z)) && level.getBlockState(citadel.stand.below()).isFaceSturdy(level, citadel.stand.below(), Direction.UP);
        Vec3 spot = free ? stand : Ground.free(level, type, citadel.stand, SEARCH, false);
        FirstArcanist boss = spot == null ? null : type.create(level);
        if (boss == null) return false;
        boss.moveTo(spot.x, spot.y, spot.z, citadel.yaw, 0);
        boss.setYBodyRot(citadel.yaw);
        boss.setYHeadRot(citadel.yaw);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(citadel.throne), MobSpawnType.STRUCTURE, null, null);
        boss.setCitadel(citadel.origin);
        if (!level.addFreshEntity(boss)) return false;
        boolean first = citadel.state == State.VACANT;
        citadel.boss = boss.getUUID();
        citadel.state = State.ACTIVE;
        citadel.ritual = 0;
        setDirty();
        if (first) return true;
        SpellFx.around(level, ParticleTypes.END_ROD, boss, 80, 0.2);
        SpellFx.sound(level, boss.position(), SoundEvents.WITHER_SPAWN, 1.5f, 0.8f);
        return true;
    }

    // ------------------------------------------------------------------ death

    /** The boss died, wherever that was. */
    public void bossGone(ServerLevel level, @Nullable BlockPos origin, UUID boss) {
        fallen.put(boss, level.getGameTime() + ArcaneEcho.LIFETIME);
        setDirty();
        Citadel citadel = origin == null ? null : citadels.get(origin);
        if (citadel == null || !boss.equals(citadel.boss)) return;
        citadel.boss = null;
        citadel.state = State.DEFEATED;
        citadel.restUntil = level.getGameTime() + REST_TICKS;
    }

    public boolean isFallen(UUID boss) { return fallen.containsKey(boss); }
}
