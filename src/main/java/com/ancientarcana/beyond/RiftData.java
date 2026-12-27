package com.ancientarcana.beyond;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.BeyondBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.*;

/**
 * Every portal to the Arcane Beyond and every ritual under way. Portals are known by an identifier and by the exact places of their
 * two ends, so nothing is searched for in the world and an unloaded end is never mistaken for a destroyed one.
 * <p>
 * A ritual goes through these steps, each safe to interrupt: a place is reserved on the other side; that end is built, closed; the
 * Cores are paid and the portal is written down as paid; both ends open. What is paid is never asked for again.
 */
public final class RiftData extends SavedData {
    public static final ResourceKey<Level> BEYOND = ResourceKey.create(Registries.DIMENSION, AncientArcana.id("arcane_beyond"));
    public static final int RITUAL_TICKS = 240;
    /** How long a finished ritual waits for the other side to be generated. */
    private static final int PATIENCE = 1200, CHECK_INTERVAL = 20;
    private static final String NAME = "ancientarcana_rifts";

    /** What an altar is doing. Active and dormant ones have a portal that is already paid for. */
    public enum AltarState { INCOMPLETE, READY, RITUAL, ACTIVE, DORMANT }

    /** What the altar answers to whoever touches it: a message and, if something is wrong, where. */
    public record Answer(String key, @Nullable BlockPos where, Object... args) {
        static Answer of(String key, Object... args) { return new Answer(key, null, args); }

        void tell(ServerLevel level, Player player) {
            player.displayClientMessage(Component.translatable("message.ancientarcana.convergence." + key, args).withStyle(ChatFormatting.LIGHT_PURPLE), true);
            if (where != null && player instanceof ServerPlayer reader) level.sendParticles(reader, ParticleTypes.END_ROD, true, where.getX() + 0.5, where.getY() + 0.5, where.getZ() + 0.5, 24, 0.35, 0.35, 0.35, 0.01);
        }
    }

    /** One end of a portal. */
    public static final class Endpoint {
        public final ResourceKey<Level> dimension;
        /** To which side the structure is turned. Whoever rebuilds it may turn it. */
        public Direction facing;
        public final ConvergenceStructure shape;
        /** Made by the magic instead of by players, which allows it to be mended. */
        public final boolean conjured;
        BlockPos altar;
        boolean open;

        Endpoint(ResourceKey<Level> dimension, BlockPos altar, Direction facing, ConvergenceStructure shape, boolean conjured) {
            this.dimension = dimension;
            this.altar = altar;
            this.facing = facing;
            this.shape = shape;
            this.conjured = conjured;
        }

        private Endpoint(CompoundTag tag) {
            this(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(tag.getString("Dimension"))), NbtUtils.readBlockPos(tag.getCompound("Altar")),
                    Direction.from2DDataValue(tag.getInt("Facing")),
                    // Before there were circles, nothing was written.
                    tag.getString("Shape").equals("circle") ? ConvergenceStructure.CIRCLE : ConvergenceStructure.FRAME, tag.getBoolean("Conjured"));
            open = tag.getBoolean("Open");
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Dimension", dimension.location().toString());
            tag.put("Altar", NbtUtils.writeBlockPos(altar));
            tag.putInt("Facing", facing.get2DDataValue());
            tag.putString("Shape", shape == ConvergenceStructure.CIRCLE ? "circle" : "frame");
            tag.putBoolean("Conjured", conjured);
            tag.putBoolean("Open", open);
            return tag;
        }

        public BlockPos altar() { return altar; }
        public boolean isOpen() { return open; }
        public BlockPos at(int x, int y, int z) { return at(new BlockPos(x, y, z)); }
        public BlockPos at(BlockPos local) { return shape.at(altar, facing, local); }
        boolean isIn(Level level) { return level.dimension() == dimension; }

        private boolean uses(BlockPos pos) { return shape.isPart(altar, facing, pos); }
        private boolean encloses(BlockPos pos) { return shape.encloses(altar, facing, pos); }
        boolean isComplete(ServerLevel level) { return shape.isComplete(level, altar, facing); }
        boolean isFree(ServerLevel level) { return shape.firstObstacle(level, altar, facing) == null; }

        /** One position in each corner of the area it needs. */
        List<BlockPos> corners() { return shape == ConvergenceStructure.CIRCLE ? List.of(at(-5, 0, -5), at(5, 0, -5), at(-5, 0, 5), at(5, 0, 5)) : List.of(at(-4, 0, -3), at(4, 0, -3), at(-4, 0, 8), at(4, 0, 8)); }

        /** Whether everything up to the ends of its platform is loaded. */
        boolean isLoaded(ServerLevel level) {
            for (BlockPos pos : corners()) if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return false;
            return true;
        }
    }

    /** Two linked ends. Until it is paid, it is just a ritual. */
    public static final class Portal {
        public final UUID id;
        public Endpoint origin;
        public final Endpoint destination;
        private final List<UUID> deposits = new ArrayList<>();
        private boolean paid;
        private int ritual;

        private Portal(UUID id, Endpoint origin, Endpoint destination) {
            this.id = id;
            this.origin = origin;
            this.destination = destination;
        }

        private Portal(CompoundTag tag) {
            this(tag.getUUID("Id"), new Endpoint(tag.getCompound("Origin")), new Endpoint(tag.getCompound("Destination")));
            paid = tag.getBoolean("Paid");
            ritual = tag.getInt("Ritual");
            for (Tag deposit : tag.getList("Deposits", Tag.TAG_INT_ARRAY)) deposits.add(NbtUtils.loadUUID(deposit));
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Id", id);
            tag.put("Origin", origin.save());
            tag.put("Destination", destination.save());
            tag.putBoolean("Paid", paid);
            tag.putInt("Ritual", ritual);
            ListTag list = new ListTag();
            deposits.forEach(d -> list.add(NbtUtils.createUUID(d)));
            tag.put("Deposits", list);
            return tag;
        }

        public boolean isPaid() { return paid; }
        List<Endpoint> ends() { return List.of(origin, destination); }
    }

    /** An open end and the one it leads to. */
    public record Passage(Portal portal, Endpoint from, Endpoint to) {}

    private final Map<UUID, Portal> portals = new LinkedHashMap<>();
    private final Set<UUID> paidDeposits = new HashSet<>();
    /** Far ends of portals that are gone, still to be taken away. */
    private final List<Endpoint> ruins = new ArrayList<>();
    /** The portal by which each player last came to the Beyond. */
    private final Map<UUID, UUID> arrivals = new HashMap<>();

    public static RiftData get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(RiftData::load, RiftData::new, NAME); }

    // ------------------------------------------------------------------ questions

    public Collection<Portal> portals() { return Collections.unmodifiableCollection(portals.values()); }
    public boolean isPaid(UUID deposit) { return paidDeposits.contains(deposit); }

    /** Whether a ritual under way needs this block to stay as it is. */
    public boolean isReserved(Level level, BlockPos pos) {
        return portals.values().stream().anyMatch(p -> !p.paid && p.origin.isIn(level) && p.origin.uses(pos));
    }

    @Nullable
    public Passage passage(Level level, BlockPos rift) {
        for (Portal portal : portals.values()) {
            if (!portal.paid) continue;
            for (Endpoint end : portal.ends()) {
                if (end.open && end.isIn(level) && end.encloses(rift)) return new Passage(portal, end, end == portal.origin ? portal.destination : portal.origin);
            }
        }
        return null;
    }

    void arrived(Player player, Portal portal) {
        arrivals.put(player.getUUID(), portal.id);
        setDirty();
    }

    /** End from which the player came, if they came through a portal. */
    @Nullable
    Endpoint lastOrigin(Player player) {
        Portal portal = portals.get(arrivals.get(player.getUUID()));
        return portal == null ? null : portal.origin;
    }

    // ------------------------------------------------------------------ altar

    public AltarState state(ServerLevel level, BlockPos altar) {
        for (Portal portal : portals.values()) for (Endpoint end : portal.ends()) {
            if (end.isIn(level) && end.altar.equals(altar)) return !portal.paid ? AltarState.RITUAL : end.open ? AltarState.ACTIVE : AltarState.DORMANT;
        }
        BlockState state = level.getBlockState(altar);
        return state.is(BeyondBlocks.CONVERGENCE_ALTAR.get()) && problem(level, circle(level, altar)) == null ? AltarState.READY : AltarState.INCOMPLETE;
    }

    /** The open rift that the altar here has to draw, or null. */
    @Nullable
    Endpoint framelessRift(Level level, BlockPos altar) {
        for (Portal portal : portals.values()) for (Endpoint end : portal.ends()) {
            if (portal.paid && end.open && end.shape == ConvergenceStructure.CIRCLE && end.isIn(level) && end.altar.equals(altar)) return end;
        }
        return null;
    }

    /** The circle around an altar, turned as it was built. */
    private static Endpoint circle(Level level, BlockPos altar) {
        BlockState state = level.getBlockState(altar);
        Direction facing = state.is(BeyondBlocks.CONVERGENCE_ALTAR.get()) ? state.getValue(ConvergenceAltarBlock.FACING) : Direction.NORTH;
        return new Endpoint(level.dimension(), altar, ConvergenceStructure.CIRCLE.orientation(level, altar, facing), ConvergenceStructure.CIRCLE, false);
    }

    /** Begins a ritual or wakes the portal that was here. */
    public Answer touchAltar(ServerLevel level, BlockPos pos, @Nullable Player player) {
        for (Portal portal : portals.values()) for (Endpoint end : portal.ends()) {
            if (!end.isIn(level) || !end.altar.equals(pos)) continue;
            if (!portal.paid) return Answer.of("ritual");
            if (end == portal.origin && end.shape == ConvergenceStructure.FRAME && !end.isComplete(level)) {
                // Whoever builds the circle where an old portal was keeps what was already paid.
                Endpoint circle = circle(level, pos);
                boolean complete = circle.isLoaded(level) && circle.isComplete(level);
                // With most of the frame gone, what is missing is a part of the circle.
                if (!complete && end.shape.countWrong(level, pos, end.facing) > end.shape.parts().size() / 2) return reopen(level, circle);
                if (complete) {
                    if (end.open) close(level, end);
                    portal.origin = end = circle;
                    setDirty();
                }
            }
            if (!end.open && !end.conjured) {
                end.facing = end.shape.orientation(level, pos, end.facing);
                setDirty();
            }
            return reopen(level, end);
        }
        Endpoint origin = circle(level, pos);
        Answer problem = problem(level, origin);
        if (problem != null) return problem;
        ServerLevel beyond = level.getServer().getLevel(BEYOND);
        Endpoint destination = beyond == null ? null : RiftBuilder.reserve(beyond, pos, origin.facing, this);
        if (destination == null) return Answer.of("no_destination");

        Portal portal = new Portal(UUID.randomUUID(), origin, destination);
        portals.put(portal.id, portal);
        setDirty();
        RiftTravel.hold(beyond, destination);
        SpellFx.sound(level, Vec3.atCenterOf(pos), SoundEvents.BEACON_ACTIVATE, 1.2f, 0.6f);
        return Answer.of("begins");
    }

    /** What is missing for a ritual, or null. */
    @Nullable
    private static Answer problem(ServerLevel level, Endpoint end) {
        if (level.dimension() != Level.OVERWORLD) return Answer.of("wrong_dimension");
        if (!end.isLoaded(level)) return Answer.of("unloaded");
        Answer shape = shapeProblem(level, end);
        if (shape != null) return shape;
        // The first portals had another ritual, which is not known anymore.
        if (end.shape != ConvergenceStructure.CIRCLE) return Answer.of("broken");
        BlockPos barrier = end.shape.firstBarrier(level, end.altar, end.facing);
        if (barrier != null) return new Answer("access", barrier);
        Set<Item> cores = new HashSet<>();
        for (BlockPos local : ConvergenceStructure.PEDESTALS) {
            BlockPos pos = end.at(local);
            ItemStack core = level.getBlockEntity(pos) instanceof OfferingBlockEntity pedestal ? pedestal.item() : ItemStack.EMPTY;
            if (core.isEmpty()) return new Answer("cores", pos.above());
            if (!cores.add(core.getItem())) return new Answer("repeated", pos.above(), core.getHoverName());
        }
        return level.getBlockEntity(end.altar) instanceof OfferingBlockEntity altar && !altar.item().isEmpty() ? null : Answer.of("catalyst");
    }

    @Nullable
    private static Answer shapeProblem(ServerLevel level, Endpoint end) {
        ConvergenceStructure.Part wrong = end.shape.firstWrong(level, end.altar, end.facing);
        if (wrong != null) {
            BlockPos pos = end.at(wrong.offset());
            return new Answer("missing", pos, wrong.kind().block().getName(), pos.getX(), pos.getY(), pos.getZ());
        }
        BlockPos obstacle = end.shape.firstObstacle(level, end.altar, end.facing);
        return obstacle == null ? null : new Answer("interior", obstacle, obstacle.getX(), obstacle.getY(), obstacle.getZ());
    }

    private Answer reopen(ServerLevel level, Endpoint end) {
        if (end.open) return Answer.of("open");
        if (end.conjured) RiftBuilder.mend(level, end);
        Answer problem = shapeProblem(level, end);
        if (problem != null) return problem;
        open(level, end);
        SpellFx.sound(level, Vec3.atCenterOf(end.altar), SoundEvents.BEACON_ACTIVATE, 1, 1);
        return Answer.of("reopened");
    }

    // ------------------------------------------------------------------ opening and closing

    /** Fills the frame, which must be whole. */
    void open(ServerLevel level, Endpoint end) {
        end.open = true;
        setDirty();
        fill(level, end);
    }

    private static void fill(ServerLevel level, Endpoint end) {
        BlockState rift = BeyondBlocks.ARCANE_RIFT.get().defaultBlockState().setValue(ArcaneRiftBlock.AXIS, end.facing.getClockWise().getAxis())
                .setValue(ArcaneRiftBlock.FRAMED, end.shape == ConvergenceStructure.FRAME);
        for (BlockPos local : end.shape.interior()) if (level.getBlockState(end.at(local)).isAir()) level.setBlock(end.at(local), rift, Block.UPDATE_ALL);
        decorate(level, end, 8, true);
    }

    /** Lights the runes and tells the altar what to show. */
    private static void decorate(ServerLevel level, Endpoint end, int runes, boolean rift) {
        if (end.shape != ConvergenceStructure.CIRCLE) return;
        for (ConvergenceStructure.Part part : end.shape.parts()) {
            if (part.kind() != ConvergenceStructure.Kind.RUNE) continue;
            BlockPos pos = end.at(part.offset());
            BlockState state = level.getBlockState(pos);
            boolean lit = runes-- > 0;
            if (part.matches(state) && state.getValue(ConvergenceParts.Rune.LIT) != lit) level.setBlock(pos, state.setValue(ConvergenceParts.Rune.LIT, lit), Block.UPDATE_ALL);
        }
        if (level.getBlockEntity(end.altar) instanceof ConvergenceAltarBlockEntity altar) altar.showRift(rift, end.facing);
    }

    private void close(ServerLevel level, Endpoint end) {
        end.open = false;
        setDirty();
        for (BlockPos local : end.shape.interior()) if (level.getBlockState(end.at(local)).is(BeyondBlocks.ARCANE_RIFT.get())) level.removeBlock(end.at(local), false);
        decorate(level, end, 0, false);
        SpellFx.sound(level, Vec3.atCenterOf(end.at(end.shape.interior().get(4))), SoundEvents.BEACON_DEACTIVATE, 1, 0.7f);
    }

    /** Losing any block of its structure closes that end only, except for the altar where the ritual was made: without it there is no portal. */
    void blockRemoved(ServerLevel level, BlockPos pos) {
        for (Portal portal : List.copyOf(portals.values())) {
            if (!portal.paid) continue; // the ritual notices by itself
            if (portal.origin.isIn(level) && portal.origin.altar.equals(pos)) dissolve(level, portal);
            else for (Endpoint end : portal.ends()) if (end.open && end.isIn(level) && end.uses(pos)) close(level, end);
        }
    }

    /** Ends a portal for good, leaving nothing that could be in the way of another one. */
    private void dissolve(ServerLevel level, Portal portal) {
        if (portal.origin.open) close(level, portal.origin);
        portals.remove(portal.id);
        ruins.add(portal.destination);
        setDirty();
    }

    /** Whether the altar of the portal is known to be gone. */
    private static boolean isAbandoned(ServerLevel level, Portal portal) {
        BlockPos altar = portal.origin.altar;
        return level.getChunkSource().getChunkNow(altar.getX() >> 4, altar.getZ() >> 4) != null && !level.getBlockState(altar).is(BeyondBlocks.CONVERGENCE_ALTAR.get());
    }

    /** Takes away what the magic had built on the other side of portals that are gone, as soon as it is loaded. */
    private void clearRuins(ServerLevel beyond, boolean ask) {
        for (Endpoint ruin : List.copyOf(ruins)) {
            if (!ruin.isLoaded(beyond)) {
                if (ask) RiftTravel.hold(beyond, ruin);
                continue;
            }
            if (ruin.open) close(beyond, ruin);
            for (ConvergenceStructure.Part part : ruin.shape.parts()) {
                BlockPos pos = ruin.at(part.offset());
                BlockState state = beyond.getBlockState(pos);
                if (part.matches(state) && state.getValue(ConvergenceStoneBlock.BOUND)) beyond.removeBlock(pos, false);
            }
            ruins.remove(ruin);
            setDirty();
        }
    }

    // ------------------------------------------------------------------ ticking

    void tick(MinecraftServer server) {
        boolean check = server.getTickCount() % CHECK_INTERVAL == 0;
        ServerLevel beyond = server.getLevel(BEYOND);
        if (!ruins.isEmpty() && beyond != null) clearRuins(beyond, check);
        if (portals.isEmpty()) return;
        List<Portal> failed = new ArrayList<>(), abandoned = new ArrayList<>();
        for (Portal portal : portals.values()) {
            if (!portal.paid) {
                if (!perform(server, portal)) failed.add(portal);
            } else if (check) {
                ServerLevel home = server.getLevel(portal.origin.dimension);
                if (home != null && isAbandoned(home, portal)) abandoned.add(portal);
                else for (Endpoint end : portal.ends()) {
                    ServerLevel level = server.getLevel(end.dimension);
                if (end.open && level != null && end.isLoaded(level)) verify(level, end);
                }
            }
        }
        for (Portal portal : abandoned) dissolve(server.getLevel(portal.origin.dimension), portal);
        for (Portal portal : failed) {
            portals.remove(portal.id);
            setDirty();
        }
    }

    /** Catches changes made without telling the blocks, and restores what a crash may have undone. */
    private void verify(ServerLevel level, Endpoint end) {
        if (end.isComplete(level)) fill(level, end);
        else close(level, end);
    }

    /** One tick of a ritual. @return false when it is over without a portal; everything offered is then still in its place */
    private boolean perform(MinecraftServer server, Portal portal) {
        ServerLevel level = server.getLevel(portal.origin.dimension), beyond = server.getLevel(BEYOND);
        if (level == null || beyond == null) return false;
        if (!portal.origin.isLoaded(level)) return true; // waits for somebody to come back
        Vec3 altar = Vec3.atCenterOf(portal.origin.altar);
        boolean late = portal.ritual > RITUAL_TICKS + PATIENCE;
        if (late || problem(level, portal.origin) != null) {
            SpellFx.sound(level, altar, SoundEvents.BEACON_DEACTIVATE, 1.2f, 0.6f);
            tell(level, altar, late ? "no_destination" : "broken");
            offerings(level, portal.origin).forEach(o -> o.showRitual(-1));
            decorate(level, portal.origin, 0, false);
            return false;
        }
        portal.ritual++;
        setDirty();
        if (portal.ritual % 100 == 1) RiftTravel.hold(beyond, portal.destination);
        show(level, portal);
        if (portal.ritual < RITUAL_TICKS || ruins.stream().anyMatch(r -> r.altar.closerThan(portal.destination.altar, 64)) || !portal.destination.isLoaded(beyond)) return true;

        RiftBuilder.build(beyond, portal.destination, this);
        for (OfferingBlockEntity offering : offerings(level, portal.origin)) {
            UUID deposit = offering.deposit();
            if (deposit != null) {
                portal.deposits.add(deposit);
                paidDeposits.add(deposit);
            }
            offering.pay();
            offering.showRitual(-1);
        }
        portal.paid = true;
        open(beyond, portal.destination);
        open(level, portal.origin);
        // Written down at once, so that the payment is known even if the game does not get to save the chunks.
        server.overworld().getDataStorage().save();

        SpellFx.sound(level, altar, SoundEvents.END_PORTAL_SPAWN, 0.7f, 1.1f);
        Vec3 rift = altar.add(0, 2.5, 0);
        level.sendParticles(ParticleTypes.END_ROD, rift.x, rift.y + 0.5, rift.z, 70, 0.9, 1.2, 0.9, 0.12);
        for (ServerPlayer player : near(level, altar, 24)) if (MagicCapability.get(player).discoverBeyond()) SpellEngine.sync(player);
        return true;
    }

    private static List<ServerPlayer> near(ServerLevel level, Vec3 pos, double radius) { return level.getPlayers(p -> p.distanceToSqr(pos) < radius * radius); }

    private static void tell(ServerLevel level, Vec3 pos, String key) {
        near(level, pos, 16).forEach(p -> p.displayClientMessage(Component.translatable("message.ancientarcana.convergence." + key).withStyle(ChatFormatting.LIGHT_PURPLE), true));
    }

    /** The pedestals, in the order of {@link ConvergenceStructure#PEDESTALS}, and the altar. */
    private static List<OfferingBlockEntity> offerings(ServerLevel level, Endpoint end) {
        List<OfferingBlockEntity> found = new ArrayList<>();
        for (BlockPos local : ConvergenceStructure.PEDESTALS) if (level.getBlockEntity(end.at(local)) instanceof OfferingBlockEntity o) found.add(o);
        if (level.getBlockEntity(end.altar) instanceof OfferingBlockEntity o) found.add(o);
        return found;
    }

    /**
     * Four parts of three seconds: the runes awake, the schools converge on the Catalyst, it rises, and the rift grows. Here are the
     * particles, sounds and runes; what floats, shines and grows is drawn by the renderer of the altar.
     */
    private static void show(ServerLevel level, Portal portal) {
        int t = Math.min(portal.ritual, RITUAL_TICKS), quarter = RITUAL_TICKS / 4;
        Endpoint end = portal.origin;
        offerings(level, end).forEach(o -> o.showRitual(portal.ritual));
        decorate(level, end, Math.min(8, 1 + t * 8 / quarter), false);
        float progress = (float) t / RITUAL_TICKS;
        Vec3 heart = Vec3.atCenterOf(end.altar).add(0, 0.9 + 2 * Mth.clamp((t - 2f * quarter) / quarter, 0, 1), 0);
        if (portal.ritual % 20 == 1) SpellFx.sound(level, heart, SoundEvents.BEACON_AMBIENT, 0.8f + progress * 0.7f, 0.5f + progress * 0.9f);
        if (portal.ritual % quarter == 1 && portal.ritual < RITUAL_TICKS) SpellFx.sound(level, heart, SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f, 0.5f + progress);
        if (t == 3 * quarter) SpellFx.sound(level, heart, SoundEvents.END_PORTAL_FRAME_FILL, 1, 0.6f);
        if (portal.ritual % 2 != 0) return;

        if (t > quarter) for (OfferingBlockEntity offering : offerings(level, end)) {
            if (!(offering instanceof CorePedestalBlockEntity)) continue;
            Vec3 from = Vec3.atCenterOf(offering.getBlockPos()).add(0, 1.2, 0);
            double way = t * 0.03 % 1;
            Vec3 p = from.lerp(heart, way);
            level.sendParticles(new DustParticleOptions(color(CorePedestalBlockEntity.school(offering.item()), t), 1.1f), p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0);
        }
        if (t > quarter) {
            double angle = t * 0.16, radius = 1.8 - progress * 0.6;
            level.sendParticles(ParticleTypes.END_ROD, heart.x + Math.cos(angle) * radius, heart.y, heart.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
        }
        if (t > 2 * quarter && t % 6 == 0) for (ConvergenceStructure.Part part : end.shape.parts()) {
            if (part.kind() != ConvergenceStructure.Kind.SLAB) continue;
            Vec3 top = Vec3.atCenterOf(end.at(part.offset()));
            level.sendParticles(ParticleTypes.ENCHANT, top.x, top.y + 0.8, top.z, 5, 0.2, 0.2, 0.2, 0.3);
        }
        if (t > 3 * quarter) level.sendParticles(ParticleTypes.REVERSE_PORTAL, heart.x, heart.y, heart.z, 3, 0.5, 0.9, 0.5, 0.02);
    }

    /** That of the school; the Elemental one goes through all of its elements. */
    private static Vector3f color(int school, int time) {
        if (school == 1) return new Vector3f(1, 0.9f, 0.55f);
        if (school == 2) return new Vector3f(0.63f, 0.38f, 1);
        int rgb = Mth.hsvToRgb(time * 0.02f % 1, 0.7f, 1);
        return new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
    }

    // ------------------------------------------------------------------ persistence

    public static RiftData load(CompoundTag tag) {
        RiftData data = new RiftData();
        for (Tag entry : tag.getList("Portals", Tag.TAG_COMPOUND)) {
            Portal portal = new Portal((CompoundTag) entry);
            data.portals.put(portal.id, portal);
            data.paidDeposits.addAll(portal.deposits);
        }
        // Payments outlive their portals: a chunk older than them must not give anything back.
        for (Tag deposit : tag.getList("Paid", Tag.TAG_INT_ARRAY)) data.paidDeposits.add(NbtUtils.loadUUID(deposit));
        for (Tag ruin : tag.getList("Ruins", Tag.TAG_COMPOUND)) data.ruins.add(new Endpoint((CompoundTag) ruin));
        CompoundTag arrivals = tag.getCompound("Arrivals");
        for (String player : arrivals.getAllKeys()) data.arrivals.put(UUID.fromString(player), arrivals.getUUID(player));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        portals.values().forEach(p -> list.add(p.save()));
        tag.put("Portals", list);
        ListTag paid = new ListTag(), gone = new ListTag();
        paidDeposits.forEach(d -> paid.add(NbtUtils.createUUID(d)));
        ruins.forEach(r -> gone.add(r.save()));
        tag.put("Paid", paid);
        tag.put("Ruins", gone);
        CompoundTag players = new CompoundTag();
        arrivals.forEach((player, portal) -> players.putUUID(player.toString(), portal));
        tag.put("Arrivals", players);
        return tag;
    }
}
