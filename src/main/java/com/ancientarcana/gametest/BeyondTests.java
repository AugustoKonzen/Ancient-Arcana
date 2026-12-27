package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.beyond.*;
import com.ancientarcana.beyond.ConvergenceStructure.Kind;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.registry.BeyondBlocks;
import com.ancientarcana.registry.ModItems;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static com.ancientarcana.gametest.AncientArcanaTests.check;

/** The ritual of convergence, its portals and the materials of The Arcane Beyond. Run with {@code ./gradlew runGameTestServer}. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BeyondTests {
    private static final String ARENA = "gametest/arena";
    private static final BlockPos ALTAR = new BlockPos(12, 3, 12);
    private static final ConvergenceStructure CIRCLE = ConvergenceStructure.CIRCLE, FRAME = ConvergenceStructure.FRAME;

    private BeyondTests() {}

    // ------------------------------------------------------------------ helpers

    /** The server of the tests has no dimensions from data packs, so the real file is read here. */
    static ServerLevel beyond(MinecraftServer server) {
        ServerLevel there = server.getLevel(RiftData.BEYOND);
        if (there != null) return there;
        ServerLevel level = create(server, server.getWorldData().worldGenOptions().seed());
        server.forgeGetWorldMap().put(RiftData.BEYOND, level);
        server.markWorldsDirty();
        return level;
    }

    private static LevelStem stem(MinecraftServer server) {
        try (var in = new InputStreamReader(server.getResourceManager().open(AncientArcana.id("dimension/arcane_beyond.json")), StandardCharsets.UTF_8)) {
            return LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, server.registryAccess()), JsonParser.parseReader(in)).getOrThrow(false, com.mojang.logging.LogUtils.getLogger()::error);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ServerLevel create(MinecraftServer server, long seed) {
        LevelStorageSource.LevelStorageAccess storage = ObfuscationReflectionHelper.getPrivateValue(MinecraftServer.class, server, "f_129744_");
        return new ServerLevel(server, net.minecraft.Util.backgroundExecutor(), storage, server.getWorldData().overworldData(), RiftData.BEYOND, stem(server), new LoggerChunkProgressListener(1), false,
                BiomeManager.obfuscateSeed(seed), List.of(), false, null);
    }

    private static BlockPos at(GameTestHelper helper, Direction facing, BlockPos local) { return CIRCLE.at(helper.absolutePos(ALTAR), facing, local); }
    private static RiftData data(GameTestHelper helper) { return RiftData.get(helper.getLevel().getServer()); }

    private static void lay(GameTestHelper helper, ConvergenceStructure shape, BlockPos altar, Direction facing) {
        for (ConvergenceStructure.Part part : shape.parts()) helper.getLevel().setBlockAndUpdate(shape.at(helper.absolutePos(altar), facing, part.offset()), part.state(facing));
    }

    /** The circle with everything the ritual asks for. */
    private static void prepare(GameTestHelper helper, Direction facing) {
        beyond(helper.getLevel().getServer());
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) helper.setBlock(x, 1, z, Blocks.STONE);
        lay(helper, CIRCLE, ALTAR, facing);
        for (int i = 0; i < 4; i++) holder(helper, facing, i).insert(new ItemStack(offering(i)));
    }

    /** What goes in each place: the three Cores and the Catalyst. */
    private static Item offering(int i) { return List.of(ModItems.PRIMORDIAL_CORE.get(), ModItems.RADIANT_CORE.get(), ModItems.SOUL_CORE.get(), ModItems.ARCANE_CATALYST.get()).get(i); }
    private static BlockPos place(int i) { return i == 3 ? BlockPos.ZERO : ConvergenceStructure.PEDESTALS.get(i); }
    private static OfferingBlockEntity holder(GameTestHelper helper, Direction facing, int i) { return (OfferingBlockEntity) helper.getLevel().getBlockEntity(at(helper, facing, place(i))); }

    private static int offered(GameTestHelper helper, Direction facing) {
        int count = 0;
        for (int i = 0; i < 4; i++) if (holder(helper, facing, i).item().is(offering(i))) count++;
        return count;
    }

    private static List<ItemEntity> dropped(ServerLevel level, BlockPos pos, Item item) { return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3), e -> e.getItem().is(item)); }

    private static void click(ServerPlayer player, BlockPos pos) {
        player.level().getBlockState(pos).use(player.level(), player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static String touch(GameTestHelper helper, Direction facing) { return data(helper).touchAltar(helper.getLevel(), helper.absolutePos(ALTAR), null).key(); }
    private static void expect(String actual, String expected) { check(actual.equals(expected), "expected the answer \"" + expected + "\" but was \"" + actual + "\""); }

    private static RiftData.Portal portal(GameTestHelper helper) {
        BlockPos altar = helper.absolutePos(ALTAR);
        return data(helper).portals().stream().filter(p -> p.origin.altar().equals(altar)).findFirst().orElse(null);
    }

    private static boolean isRift(Level level, BlockPos pos) { return level.getBlockState(pos).is(BeyondBlocks.ARCANE_RIFT.get()); }

    /** Performs the whole ritual and goes on once the portal is open. */
    private static void whenOpen(GameTestHelper helper, Direction facing, Runnable then) {
        expect(touch(helper, facing), "begins");
        boolean[] done = {false};
        helper.onEachTick(() -> {
            RiftData.Portal portal = portal(helper);
            if (done[0] || portal == null || !portal.isPaid()) return;
            done[0] = true;
            then.run();
        });
    }

    private static ServerPlayer visitor(GameTestHelper helper) {
        ServerPlayer player = AncientArcanaTests.player(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return player;
    }

    private static void enter(ServerPlayer player, RiftData.Endpoint end) {
        player.hasChangedDimension();
        BlockPos rift = end.at(end.shape.interior().get(1));
        player.moveTo(rift.getX() + 0.5, rift.getY(), rift.getZ() + 0.5);
    }

    // ------------------------------------------------------------------ ritual

    private static void orientation(GameTestHelper helper, Direction facing, Direction altarFacing, int first) {
        ServerPlayer player = visitor(helper);
        prepare(helper, facing);
        // The altar is turned to any side, and the Cores are in any order.
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(ALTAR), BeyondBlocks.CONVERGENCE_ALTAR.get().defaultBlockState().setValue(ConvergenceAltarBlock.FACING, altarFacing));
        if (holder(helper, facing, 3).item().isEmpty()) holder(helper, facing, 3).insert(new ItemStack(offering(3)));
        for (int i = 0; i < 3; i++) holder(helper, facing, i).insert(new ItemStack(offering(first == 3 ? 2 - i : (i + first) % 3)));
        ServerLevel level = helper.getLevel();
        long start = level.getGameTime();
        whenOpen(helper, facing, () -> {
            check(level.getGameTime() - start >= RiftData.RITUAL_TICKS - 1, "the ritual was too quick");
            RiftData.Portal portal = portal(helper);
            check(java.util.stream.IntStream.range(0, 4).allMatch(i -> holder(helper, facing, i).item().isEmpty()), "something was not consumed");
            check(data(helper).state(level, helper.absolutePos(ALTAR)) == RiftData.AltarState.ACTIVE, "the altar is not active");
            ServerLevel beyond = beyond(level.getServer());
            for (BlockPos local : CIRCLE.interior()) check(isRift(level, portal.origin.at(local)), "the rift does not fill its place");
            for (BlockPos local : FRAME.interior()) check(isRift(beyond, portal.destination.at(local)), "the rift does not fill the frame of the other side");
            for (ConvergenceStructure.Part part : CIRCLE.parts()) if (part.kind() == Kind.RUNE) check(level.getBlockState(portal.origin.at(part.offset())).getValue(ConvergenceParts.Rune.LIT), "a rune is dark");
            for (int x = -4; x <= 4; x++) for (int z = 0; z <= 8; z++) {
                BlockPos floor = portal.destination.at(x, -1, z);
                check(beyond.getBlockState(floor).isFaceSturdy(beyond, floor, Direction.UP), "the platform has a hole");
            }
            BlockPos altar = helper.absolutePos(ALTAR), other = portal.destination.altar();
            check(Math.max(Math.abs(altar.getX() - other.getX()), Math.abs(altar.getZ() - other.getZ())) <= 24 * 14, "the destination is too far");
            enter(player, portal.origin);
            long entered = level.getGameTime();
            int[] stage = {0};
            helper.onEachTick(() -> {
                if (stage[0] == 0 && player.level() == beyond) {
                    check(level.getGameTime() - entered >= 19, "crossed without a second of contact");
                    BlockPos feet = player.blockPosition();
                    check(beyond.getBlockState(feet.below()).isFaceSturdy(beyond, feet.below(), Direction.UP), "arrived over nothing");
                    for (int y = 0; y < 3; y++) check(beyond.getBlockState(feet.above(y)).getCollisionShape(beyond, feet.above(y)).isEmpty(), "arrived inside a block");
                    check(Direction.fromYRot(player.getYRot()) == facing, "does not look away from the portal");
                    check(MagicCapability.get(player).knowsBeyond(), "crossing does not reveal the chapter of the grimoire");
                    stage[0] = 1;
                    helper.runAfterDelay(5, () -> enter(player, portal.destination)); // it must have left the rift
                } else if (stage[0] == 1 && player.level() == level) {
                    check(level.getGameTime() - entered >= 119, "came back during the cooldown");
                    check(player.distanceToSqr(Vec3.atCenterOf(altar)) < 100, "came back somewhere else");
                    check(Direction.fromYRot(player.getYRot()) == facing.getOpposite() && level.noCollision(player), "came back badly");
                    player.discard();
                    helper.succeed();
                }
            });
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 1600) public static void ritualNorth(GameTestHelper helper) { orientation(helper, Direction.NORTH, Direction.EAST, 0); }
    @GameTest(template = ARENA, timeoutTicks = 1600) public static void ritualEast(GameTestHelper helper) { orientation(helper, Direction.EAST, Direction.WEST, 1); }
    @GameTest(template = ARENA, timeoutTicks = 1600) public static void ritualSouth(GameTestHelper helper) { orientation(helper, Direction.SOUTH, Direction.SOUTH, 2); }
    @GameTest(template = ARENA, timeoutTicks = 1600) public static void ritualWest(GameTestHelper helper) { orientation(helper, Direction.WEST, Direction.NORTH, 3); }

    @GameTest(template = ARENA)
    public static void ritualRefusals(GameTestHelper helper) {
        Direction facing = Direction.EAST;
        prepare(helper, facing);
        ServerLevel level = helper.getLevel();
        BlockPos altar = helper.absolutePos(ALTAR);
        // Every single block matters, and the answer tells which one it is.
        for (ConvergenceStructure.Part part : CIRCLE.parts()) {
            if (part.kind() == Kind.ALTAR || part.kind() == Kind.PEDESTAL) continue;
            BlockPos pos = at(helper, facing, part.offset());
            BlockState state = level.getBlockState(pos);
            level.setBlock(pos, Blocks.GLASS.defaultBlockState(), Block.UPDATE_CLIENTS);
            RiftData.Answer answer = data(helper).touchAltar(level, altar, null);
            check(answer.key().equals("missing") && pos.equals(answer.where()), "a wrong block at " + part.offset() + " got the answer " + answer);
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
        BlockPos pillar = at(helper, facing, new BlockPos(3, 1, 3)), slab = at(helper, facing, new BlockPos(3, 2, 3));
        level.setBlockAndUpdate(pillar, BeyondBlocks.CONVERGENCE_PILLAR.get().defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X));
        expect(touch(helper, facing), "missing");
        level.setBlockAndUpdate(pillar, BeyondBlocks.CONVERGENCE_PILLAR.get().defaultBlockState());
        level.setBlockAndUpdate(slab, BeyondBlocks.CONVERGENCE_SLAB.get().defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
        expect(touch(helper, facing), "missing");
        level.setBlockAndUpdate(slab, BeyondBlocks.CONVERGENCE_SLAB.get().defaultBlockState());

        for (BlockPos local : CIRCLE.interior()) {
            BlockPos pos = at(helper, facing, local);
            level.setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
            expect(touch(helper, facing), "interior");
            level.removeBlock(pos, false);
        }
        BlockPos way = at(helper, facing, new BlockPos(0, 0, 1));
        level.setBlockAndUpdate(way, Blocks.STONE.defaultBlockState());
        expect(touch(helper, facing), "access");
        level.removeBlock(way, false);
        for (int i = 0; i < 4; i++) {
            ItemStack kept = holder(helper, facing, i).remove();
            expect(touch(helper, facing), i == 3 ? "catalyst" : "cores");
            if (i < 3) {
                holder(helper, facing, i).insert(new ItemStack(offering((i + 1) % 3)));
                expect(touch(helper, facing), "repeated");
            }
            holder(helper, facing, i).insert(kept);
        }
        check(data(helper).state(level, altar) == RiftData.AltarState.READY, "a complete altar is not ready");
        BlockPos third = at(helper, facing, place(2));
        level.removeBlock(third, false);
        expect(touch(helper, facing), "missing");
        check(dropped(level, third, offering(2)).size() == 1, "the Core of a broken pedestal was lost");
        check(data(helper).state(level, altar) == RiftData.AltarState.INCOMPLETE, "a broken altar is ready");
        expect(data(helper).touchAltar(beyond(level.getServer()), altar, null).key(), "wrong_dimension");
        check(portal(helper) == null, "a refused ritual left something behind");

        // The old structure begins nothing anymore.
        for (ConvergenceStructure.Part part : CIRCLE.parts()) level.removeBlock(at(helper, facing, part.offset()), false);
        lay(helper, FRAME, ALTAR, facing);
        for (int i = 0; i < 4; i++) {
            BlockPos pos = FRAME.at(altar, facing, place(i));
            if (i < 3) level.setBlockAndUpdate(pos, BeyondBlocks.CORE_PEDESTAL.get().defaultBlockState());
            ((OfferingBlockEntity) level.getBlockEntity(pos)).insert(new ItemStack(offering(i)));
        }
        expect(touch(helper, facing), "missing");
        helper.succeed();
    }

    /** What the hands of a player do on altar and pedestals. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void altarHands(GameTestHelper helper) {
        Direction facing = Direction.NORTH;
        ServerPlayer player = visitor(helper);
        prepare(helper, facing);
        BlockPos altar = helper.absolutePos(ALTAR);
        click(player, altar);
        check(player.getMainHandItem().is(offering(3)) && holder(helper, facing, 3).item().isEmpty(), "the Catalyst cannot be taken back");
        player.getMainHandItem().setCount(5);
        click(player, altar);
        check(player.getMainHandItem().getCount() == 4 && holder(helper, facing, 3).item().getCount() == 1, "the altar should take one Catalyst");
        click(player, altar);
        check(player.getMainHandItem().getCount() == 4, "a full altar took another Catalyst");
        check(portal(helper) == null, "placing the Catalyst began the ritual");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(offering(0)));
        click(player, altar);
        check(player.getMainHandItem().is(offering(0)) && holder(helper, facing, 3).item().is(offering(3)), "the altar took a Core");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        click(player, altar);
        check(portal(helper) != null && data(helper).state(helper.getLevel(), altar) == RiftData.AltarState.RITUAL, "sneaking with an empty hand does not begin the ritual");
        click(player, altar);
        player.setShiftKeyDown(false);
        for (int i = 0; i < 4; i++) click(player, at(helper, facing, place(i)));
        check(player.getMainHandItem().isEmpty() && offered(helper, facing) == 4, "something was taken during the ritual");
        check(data(helper).portals().stream().filter(p -> p.origin.altar().equals(altar)).count() == 1, "two rituals on the same altar");
        // Breaking the altar itself gives the Catalyst back, once.
        helper.getLevel().destroyBlock(altar, true);
        helper.runAfterDelay(5, () -> {
            check(portal(helper) == null, "the ritual goes on without its altar");
            check(dropped(helper.getLevel(), altar, offering(3)).stream().mapToInt(e -> e.getItem().getCount()).sum() == 1, "the Catalyst was lost or doubled");
            for (int i = 0; i < 3; i++) check(holder(helper, facing, i).item().is(offering(i)), "a Core was lost");
            player.discard();
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void ritualInterrupted(GameTestHelper helper) {
        Direction facing = Direction.SOUTH;
        prepare(helper, facing);
        ServerLevel level = helper.getLevel();
        BlockPos rune = at(helper, facing, new BlockPos(-2, -1, -2)), slab = at(helper, facing, new BlockPos(-3, 2, 3)), inside = at(helper, facing, new BlockPos(0, 2, 0));
        // In a different part of the ritual each time.
        Runnable[] accidents = {() -> level.removeBlock(slab, false), () -> level.setBlockAndUpdate(inside, Blocks.TORCH.defaultBlockState()),
                () -> level.explode(null, slab.getX() + 0.5, slab.getY() + 1, slab.getZ() + 0.5, 4, Level.ExplosionInteraction.TNT), () -> level.removeBlock(rune, false)};
        int[] times = {30, 90, 150, 220};
        int start = 0;
        for (int i = 0; i < 4; i++) {
            int n = i;
            helper.runAfterDelay(start + 1, () -> {
                lay(helper, CIRCLE, ALTAR, facing);
                level.removeBlock(inside, false);
                for (int j = 0; j < 4; j++) if (holder(helper, facing, j).item().isEmpty()) holder(helper, facing, j).insert(new ItemStack(offering(j)));
                expect(touch(helper, facing), "begins");
                expect(touch(helper, facing), "ritual");
            });
            helper.runAfterDelay(start + times[i], () -> {
                check(portal(helper) != null && !portal(helper).isPaid(), "the ritual ended too soon");
                accidents[n].run();
            });
            helper.runAfterDelay(start + times[i] + 5, () -> {
                check(portal(helper) == null, "the broken ritual goes on");
                for (int j = 0; j < 4; j++) check(level.getBlockEntity(at(helper, facing, place(j))) instanceof OfferingBlockEntity h ? h.item().is(offering(j)) : !dropped(level, at(helper, facing, place(j)), offering(j)).isEmpty(), "a broken ritual consumed something");
                for (ConvergenceStructure.Part part : CIRCLE.parts()) {
                    BlockState state = level.getBlockState(at(helper, facing, part.offset()));
                    check(!state.is(BeyondBlocks.CONVERGENCE_RUNE.get()) || !state.getValue(ConvergenceParts.Rune.LIT), "a rune remains lit");
                }
            });
            start += times[i] + 6;
        }
        helper.runAfterDelay(start + 2, helper::succeed);
    }

    /** Two circles that share part of their foundations do not disturb each other. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void ritualOverlap(GameTestHelper helper) {
        Direction facing = Direction.NORTH;
        prepare(helper, facing);
        BlockPos other = ALTAR.offset(-10, 0, 0);
        lay(helper, CIRCLE, other, facing);
        for (int i = 0; i < 4; i++) ((OfferingBlockEntity) helper.getLevel().getBlockEntity(CIRCLE.at(helper.absolutePos(other), facing, place(i)))).insert(new ItemStack(offering(i)));
        expect(touch(helper, facing), "begins");
        expect(data(helper).touchAltar(helper.getLevel(), helper.absolutePos(other), null).key(), "begins");
        helper.getLevel().removeBlock(helper.absolutePos(ALTAR), false);
        helper.getLevel().removeBlock(helper.absolutePos(other), false);
        helper.succeed();
    }

    // ------------------------------------------------------------------ portals

    @GameTest(template = ARENA, timeoutTicks = 1600)
    public static void portalRepair(GameTestHelper helper) {
        Direction facing = Direction.NORTH;
        prepare(helper, facing);
        whenOpen(helper, facing, () -> {
            ServerLevel level = helper.getLevel(), beyond = beyond(level.getServer());
            RiftData.Portal portal = portal(helper);
            BlockPos inside = portal.origin.at(0, 1, 0), farStone = portal.destination.at(2, 2, 3), farInside = portal.destination.at(0, 1, 3);
            for (BlockPos local : new BlockPos[]{new BlockPos(5, -2, 3), new BlockPos(4, -1, 0), new BlockPos(0, -1, 2), new BlockPos(-3, 0, -3), new BlockPos(3, 2, 3), new BlockPos(0, 0, -3)}) {
                BlockPos pos = portal.origin.at(local);
                BlockState state = level.getBlockState(pos);
                level.removeBlock(pos, false);
                check(!portal.origin.isOpen() && !isRift(level, inside), "a broken circle keeps the rift");
                check(data(helper).state(level, helper.absolutePos(ALTAR)) == RiftData.AltarState.DORMANT, "the altar is not dormant");
                check(portal.destination.isOpen() && isRift(beyond, farInside), "the other end was closed too");
                expect(touch(helper, facing), "missing");
                level.setBlockAndUpdate(pos, state);
                expect(touch(helper, facing), "reopened");
                expect(touch(helper, facing), "open");
                check(isRift(level, inside), "the rebuilt circle has no rift");
            }
            // A block of somebody else in its place is respected.
            level.removeBlock(portal.origin.at(3, 2, 3), false);
            level.setBlockAndUpdate(inside, Blocks.CHEST.defaultBlockState());
            level.setBlockAndUpdate(portal.origin.at(3, 2, 3), BeyondBlocks.CONVERGENCE_SLAB.get().defaultBlockState());
            expect(touch(helper, facing), "interior");
            check(level.getBlockState(inside).is(Blocks.CHEST), "the rift replaced the block of a player");
            level.removeBlock(inside, false);
            expect(touch(helper, facing), "reopened");

            check(Block.getDrops(beyond.getBlockState(farStone), beyond, farStone, null).isEmpty(), "a conjured stone can be harvested");
            beyond.destroyBlock(farStone, true);
            check(!portal.destination.isOpen() && !isRift(beyond, farInside) && portal.origin.isOpen(), "breaking the far end did not close just that end");
            expect(data(helper).touchAltar(beyond, portal.destination.altar(), null).key(), "reopened");
            check(isRift(beyond, farInside), "the far end was not mended");
            beyond.setBlockAndUpdate(farStone, Blocks.CHEST.defaultBlockState());
            expect(data(helper).touchAltar(beyond, portal.destination.altar(), null).key(), "missing");
            check(beyond.getBlockState(farStone).is(Blocks.CHEST), "mending replaced the block of a player");
            beyond.removeBlock(farStone, false);

            // Rebuilt with the entrance on another side.
            level.removeBlock(at(helper, facing, new BlockPos(3, 0, 0)), false);
            level.setBlockAndUpdate(at(helper, facing, new BlockPos(0, 0, 3)), BeyondBlocks.CORE_PEDESTAL.get().defaultBlockState());
            expect(touch(helper, facing), "reopened");
            check(portal.origin.facing == facing.getCounterClockWise() && isRift(level, at(helper, portal.origin.facing, new BlockPos(1, 1, 0))), "the rift did not turn with the circle: " + portal.origin.facing);
            helper.succeed();
        });
    }

    /** Without its altar a portal is over, and nothing of it is in the way of another one. */
    @GameTest(template = ARENA, timeoutTicks = 2400)
    public static void altarBroken(GameTestHelper helper) {
        Direction facing = Direction.NORTH;
        prepare(helper, facing);
        whenOpen(helper, facing, () -> {
            ServerLevel level = helper.getLevel(), beyond = beyond(level.getServer());
            RiftData data = data(helper);
            BlockPos altar = helper.absolutePos(ALTAR);
            RiftData.Portal first = portal(helper);
            CompoundTag saved = data.save(new CompoundTag()), pedestal = holder(helper, facing, 0).saveWithoutMetadata();
            level.destroyBlock(altar, true);
            check(portal(helper) == null && !isRift(level, at(helper, facing, new BlockPos(0, 1, 0))), "the portal outlives its altar");
            check(RiftData.load(data.save(new CompoundTag())).isPaid(pedestal.getUUID("Deposit")), "the payment was forgotten with the portal");
            helper.runAfterDelay(60, () -> {
                for (BlockPos local : FRAME.interior()) check(!isRift(beyond, first.destination.at(local)), "the far rift remains");
                for (ConvergenceStructure.Part part : FRAME.parts()) check(beyond.getBlockState(first.destination.at(part.offset())).isAir(), "the far frame remains");

                // What older versions left behind: a portal without its altar, next to which a new circle is built.
                java.util.Map<java.util.UUID, RiftData.Portal> live = ObfuscationReflectionHelper.getPrivateValue(RiftData.class, data, "portals");
                RiftData.Portal stale = RiftData.load(saved).portals().stream().filter(p -> p.id.equals(first.id)).findFirst().orElseThrow();
                for (ConvergenceStructure.Part part : CIRCLE.parts()) level.removeBlock(at(helper, facing, part.offset()), false);
                live.put(first.id, stale);
                BlockPos near = ALTAR.offset(1, 0, 1);
                lay(helper, CIRCLE, near, Direction.EAST);
                for (int i = 0; i < 4; i++) ((OfferingBlockEntity) level.getBlockEntity(CIRCLE.at(helper.absolutePos(near), Direction.EAST, place(i)))).insert(new ItemStack(offering(i)));
                expect(data.touchAltar(level, helper.absolutePos(near), null).key(), "begins");
                helper.succeedWhen(() -> {
                    check(!live.containsKey(first.id), "the abandoned portal remains");
                    check(data.portals().stream().anyMatch(p -> p.isPaid() && p.origin.altar().equals(helper.absolutePos(near)) && p.origin.isOpen() && p.destination.isOpen() && isRift(beyond, p.destination.at(0, 1, 3))), "the new portal did not open");
                });
            });
        });
    }

    /** A portal saved before there were circles: works both ways, is mended with its frame, and may become a circle. */
    @GameTest(template = ARENA, timeoutTicks = 1600)
    public static void legacyPortal(GameTestHelper helper) {
        Direction facing = Direction.EAST;
        ServerPlayer player = visitor(helper);
        prepare(helper, facing);
        whenOpen(helper, facing, () -> {
            ServerLevel level = helper.getLevel(), beyond = beyond(level.getServer());
            BlockPos altar = helper.absolutePos(ALTAR);
            java.util.UUID id = portal(helper).id;
            for (ConvergenceStructure.Part part : CIRCLE.parts()) if (part.kind() != Kind.ALTAR) level.removeBlock(at(helper, facing, part.offset()), false);
            for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) helper.setBlock(x, 2, z, Blocks.STONE);
            // Written as the first version did.
            CompoundTag tag = data(helper).save(new CompoundTag());
            for (var entry : tag.getList("Portals", net.minecraft.nbt.Tag.TAG_COMPOUND)) for (String end : List.of("Origin", "Destination")) ((CompoundTag) entry).getCompound(end).remove("Shape");
            RiftData.Portal old = RiftData.load(tag).portals().stream().filter(p -> p.id.equals(id)).findFirst().orElseThrow();
            java.util.Map<java.util.UUID, RiftData.Portal> live = ObfuscationReflectionHelper.getPrivateValue(RiftData.class, data(helper), "portals");
            live.put(id, old);
            check(old.isPaid() && old.origin.shape == FRAME && old.destination.shape == FRAME, "an old portal is not read as one");
            lay(helper, FRAME, ALTAR, facing);
            expect(touch(helper, facing), "reopened");
            for (BlockPos local : FRAME.interior()) check(isRift(level, FRAME.at(altar, facing, local)), "the old frame has no rift");
            BlockPos stone = old.origin.at(2, 2, 3);
            level.removeBlock(stone, false);
            check(!old.origin.isOpen(), "a broken frame keeps the rift");
            level.setBlockAndUpdate(stone, BeyondBlocks.CONVERGENCE_STONE.get().defaultBlockState());
            expect(touch(helper, facing), "reopened");
            enter(player, old.origin);
            int[] stage = {0};
            helper.onEachTick(() -> {
                if (stage[0] == 0 && player.level() == beyond) {
                    stage[0] = 1;
                    helper.runAfterDelay(5, () -> enter(player, old.destination));
                } else if (stage[0] == 1 && player.level() == level) {
                    stage[0] = 2;
                    check(player.distanceToSqr(Vec3.atCenterOf(altar)) < 100, "came back somewhere else");
                    for (ConvergenceStructure.Part part : FRAME.parts()) if (part.kind() != Kind.ALTAR) level.removeBlock(old.origin.at(part.offset()), false);
                    for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) helper.setBlock(x, 2, z, Blocks.AIR);
                    lay(helper, CIRCLE, ALTAR, facing);
                    expect(touch(helper, facing), "reopened");
                    check(old.origin.shape == CIRCLE && isRift(level, at(helper, facing, new BlockPos(0, 1, 0))) && offered(helper, facing) == 0, "the circle did not take over the old portal");
                    player.discard();
                    helper.succeed();
                }
            });
        });
    }

    /** Everything goes through the same tags as a reload of the world. */
    @GameTest(template = ARENA, timeoutTicks = 1600)
    public static void portalPersistence(GameTestHelper helper) {
        Direction facing = Direction.WEST;
        prepare(helper, facing);
        CompoundTag before = holder(helper, facing, 0).saveWithoutMetadata();
        helper.runAfterDelay(60, () -> {
            RiftData loaded = RiftData.load(data(helper).save(new CompoundTag()));
            check(loaded.portals().stream().anyMatch(p -> !p.isPaid() && p.origin.altar().equals(helper.absolutePos(ALTAR))), "a ritual under way is not saved");
        });
        whenOpen(helper, facing, () -> {
            RiftData data = data(helper);
            // The chunk of the altar was just loaded, and is sent to a player before the altar is told so.
            ConvergenceAltarBlockEntity altar = (ConvergenceAltarBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(ALTAR));
            altar.load(altar.saveWithoutMetadata());
            check(!altar.hasRift() && altar.getUpdateTag().getBoolean("Rift"), "players would not see the rift of a chunk just loaded");
            check(Direction.from2DDataValue(altar.getUpdateTag().getInt("Orientation")) == facing, "players would see the rift turned to another side");
            altar.onLoad();
            check(altar.hasRift() && altar.orientation() == facing, "the altar does not know its rift after being loaded");

            RiftData loaded = RiftData.load(data.save(new CompoundTag()));
            RiftData.Portal portal = portal(helper);
            check(loaded.portals().size() == data.portals().size() && loaded.portals().stream().anyMatch(p -> p.id.equals(portal.id) && p.isPaid() && p.origin.isOpen() && p.destination.altar().equals(portal.destination.altar())), "a portal is not saved");

            // The chunk of the pedestal went back to before the payment: the Core must not come back.
            OfferingBlockEntity pedestal = holder(helper, facing, 0);
            check(loaded.isPaid(before.getUUID("Deposit")), "the payment is not saved");
            CompoundTag after = pedestal.saveWithoutMetadata();
            pedestal.load(before);
            check(!pedestal.item().isEmpty(), "the pedestal does not save its Core");
            pedestal.onLoad();
            check(pedestal.item().isEmpty(), "a Core already paid came back");

            // The payment was lost instead: the Core must be there again.
            after.putUUID("Deposit", java.util.UUID.randomUUID());
            pedestal.load(after);
            pedestal.onLoad();
            check(pedestal.item().is(ModItems.PRIMORDIAL_CORE.get()), "a Core was lost with its payment");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 1600)
    public static void portalObstructed(GameTestHelper helper) {
        Direction facing = Direction.EAST;
        ServerPlayer player = visitor(helper);
        prepare(helper, facing);
        whenOpen(helper, facing, () -> {
            ServerLevel level = helper.getLevel(), beyond = beyond(level.getServer());
            RiftData.Portal portal = portal(helper);
            // Somebody walled the usual exit; another safe one is found.
            for (int x = -1; x <= 1; x++) for (int z = 4; z <= 6; z++) for (int y = 0; y < 3; y++) beyond.setBlockAndUpdate(portal.destination.at(x, y, z), Blocks.OBSIDIAN.defaultBlockState());
            enter(player, portal.origin);
            ItemEntity item = new ItemEntity(level, 0, 0, 0, new ItemStack(Items.APPLE));
            BlockPos rift = portal.origin.at(1, 1, 0);
            item.moveTo(rift.getX() + 0.5, rift.getY() + 0.2, rift.getZ() + 0.5);
            level.addFreshEntity(item);
            helper.succeedWhen(() -> {
                check(player.level() == beyond, "the player did not cross");
                check(beyond.noCollision(player), "arrived inside the wall");
                BlockPos below = player.blockPosition().below();
                check(beyond.getBlockState(below).isFaceSturdy(beyond, below, Direction.UP), "arrived over nothing");
                check(!beyond.getEntitiesOfClass(ItemEntity.class, new AABB(portal.destination.altar()).inflate(16), e -> e.getItem().is(Items.APPLE)).isEmpty(), "the item did not cross");

                // The way back is broken, and the sigil still leads next to it.
                level.removeBlock(portal.origin.at(3, 1, 3), false);
                player.hasChangedDimension();
                ItemStack sigil = new ItemStack(ModItems.RETURN_SIGIL.get(), 2);
                player.setItemInHand(InteractionHand.MAIN_HAND, sigil);
                sigil.use(beyond, player, InteractionHand.MAIN_HAND);
                sigil.finishUsingItem(beyond, player);
                check(player.level() == level && player.distanceToSqr(Vec3.atCenterOf(portal.origin.altar())) < 100, "the sigil did not lead to the last portal");
                check(level.noCollision(player) && sigil.getCount() == 1, "the sigil returned badly");
                player.discard();
            });
        });
    }

    // ------------------------------------------------------------------ sigil

    @GameTest(template = ARENA, timeoutTicks = 700)
    public static void returnSigil(GameTestHelper helper) {
        ServerPlayer player = visitor(helper);
        ServerLevel level = helper.getLevel(), beyond = beyond(level.getServer());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RETURN_SIGIL.get(), 2));
        ItemStack sigil = player.getMainHandItem();
        sigil.use(level, player, InteractionHand.MAIN_HAND);
        check(!player.isUsingItem(), "the sigil works outside of the Beyond");
        BlockPos stand = new BlockPos(helper.absolutePos(ALTAR).getX(), 300, helper.absolutePos(ALTAR).getZ());
        for (BlockPos pos : BlockPos.betweenClosed(stand.offset(-3, -1, -3), stand.offset(3, -1, 3))) beyond.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        player.teleportTo(beyond, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 0, 0);
        player.hasChangedDimension();
        ServerPlayer[] there = {player};
        Runnable use = () -> there[0].getMainHandItem().use(beyond, there[0], InteractionHand.MAIN_HAND);
        Runnable[] tick = {() -> {}};
        helper.onEachTick(() -> tick[0].run());
        // The connection of a test player does not tick it.
        tick[0] = () -> { if (there[0].level() == beyond) there[0].doTick(); };

        helper.runAfterDelay(70, () -> { // past the protection of newly arrived players
            use.run();
            check(player.isUsingItem(), "the sigil cannot be used in the Beyond");
        });
        helper.runAfterDelay(90, () -> {
            player.hurt(beyond.damageSources().magic(), 1);
            check(!player.isUsingItem(), "being hurt does not interrupt the sigil");
            use.run();
        });
        helper.runAfterDelay(110, () -> player.moveTo(stand.getX() + 2.5, stand.getY(), stand.getZ() + 0.5));
        helper.runAfterDelay(115, () -> {
            check(!player.isUsingItem() && player.getMainHandItem().getCount() == 2, "moving does not interrupt the sigil");
            use.run();
        });
        helper.runAfterDelay(205, () -> check(player.level() == beyond && player.isUsingItem(), "the sigil was too quick"));
        helper.runAfterDelay(225, () -> {
            check(player.level() == level.getServer().overworld(), "the sigil did not lead to the Overworld");
            check(player.getMainHandItem().getCount() == 1, "the sigil was not consumed once");
            player.discard();
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ materials

    private static List<ItemStack> loot(GameTestHelper helper, Block block, Item tool, Enchantment enchantment, int level) {
        ItemStack stack = new ItemStack(tool);
        if (enchantment != null) stack.enchant(enchantment, level);
        return Block.getDrops(block.defaultBlockState(), helper.getLevel(), helper.absolutePos(ALTAR), null, null, stack);
    }

    @GameTest(template = ARENA)
    public static void beyondLoot(GameTestHelper helper) {
        for (Object[] ore : new Object[][]{{BeyondBlocks.ARCANIUM_ORE.get(), ModItems.RAW_ARCANIUM.get()}, {BeyondBlocks.AETHERIUM_ORE.get(), ModItems.RAW_AETHERIUM.get()}}) {
            Block block = (Block) ore[0];
            int most = 0;
            for (int i = 0; i < 60; i++) {
                List<ItemStack> plain = loot(helper, block, Items.NETHERITE_PICKAXE, null, 0);
                check(plain.size() == 1 && plain.get(0).is((Item) ore[1]) && plain.get(0).getCount() == 1, block + " should drop one raw material");
                most = Math.max(most, loot(helper, block, Items.NETHERITE_PICKAXE, Enchantments.BLOCK_FORTUNE, 3).get(0).getCount());
            }
            check(most > 1 && most <= 4, block + " ignores Fortune: at most " + most);
            check(loot(helper, block, Items.NETHERITE_PICKAXE, Enchantments.SILK_TOUCH, 1).get(0).is(block.asItem()), block + " ignores Silk Touch");
        }
        for (int i = 0; i < 40; i++) {
            ItemStack shards = loot(helper, BeyondBlocks.ARCANE_CRYSTAL_CLUSTER.get(), Items.IRON_PICKAXE, null, 0).get(0);
            check(shards.is(ModItems.ARCANE_SHARD.get()) && shards.getCount() <= 3, "a cluster should drop 1 to 3 shards");
        }
        check(loot(helper, BeyondBlocks.ARCANE_CRYSTAL_CLUSTER.get(), Items.IRON_PICKAXE, Enchantments.SILK_TOUCH, 1).get(0).is(BeyondBlocks.ARCANE_CRYSTAL_CLUSTER.get().asItem()), "a cluster ignores Silk Touch");
        check(loot(helper, BeyondBlocks.ARCANE_GRASS_BLOCK.get(), Items.IRON_SHOVEL, null, 0).get(0).is(BeyondBlocks.ASTRAL_SOIL.get().asItem()), "arcane grass should drop its soil");
        check(loot(helper, BeyondBlocks.ARCANE_RIFT.get(), Items.NETHERITE_PICKAXE, Enchantments.SILK_TOUCH, 1).isEmpty(), "the rift can be taken");

        tool(BeyondBlocks.ARCANE_STONE.get(), Items.STONE_PICKAXE, Items.IRON_PICKAXE);
        tool(BeyondBlocks.VOIDSTONE.get(), Items.STONE_PICKAXE, Items.IRON_PICKAXE);
        for (Block block : List.of(BeyondBlocks.ARCANIUM_ORE.get(), BeyondBlocks.CONVERGENCE_ALTAR.get(), BeyondBlocks.CORE_PEDESTAL.get(), BeyondBlocks.CONVERGENCE_STONE.get(), BeyondBlocks.CONVERGENCE_BRICKS.get(),
                BeyondBlocks.CONVERGENCE_RUNE.get(), BeyondBlocks.CONVERGENCE_PILLAR.get(), BeyondBlocks.CONVERGENCE_SLAB.get())) tool(block, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE);
        tool(BeyondBlocks.AETHERIUM_ORE.get(), Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE);
        helper.succeed();
    }

    private static void tool(Block block, Item weak, Item enough) {
        BlockState state = block.defaultBlockState();
        check(state.requiresCorrectToolForDrops() && !new ItemStack(weak).isCorrectToolForDrops(state) && new ItemStack(enough).isCorrectToolForDrops(state), block + " asks for the wrong tool");
    }

    /** Every block has loot, a recipe or a place in the world, and every recipe was read. */
    @GameTest(template = ARENA)
    public static void beyondData(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        for (String recipe : List.of("convergence_altar", "core_pedestal", "convergence_stone", "convergence_bricks", "convergence_rune", "convergence_pillar", "convergence_slab", "arcane_catalyst", "return_sigil", "arcane_stone_bricks", "polished_arcane_stone", "voidstone_bricks", "astral_planks", "astral_door", "astral_sign", "astral_hanging_sign",
                "astral_boat", "astral_chest_boat", "arcane_crystal_block")) check(server.getRecipeManager().byKey(AncientArcana.id(recipe)).isPresent(), "missing recipe " + recipe);
        for (Block block : net.minecraftforge.registries.ForgeRegistries.BLOCKS) {
            var id = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block);
            if (!id.getNamespace().equals(AncientArcana.MOD_ID) || block == BeyondBlocks.ARCANE_RIFT.get() || block.getLootTable().equals(net.minecraft.world.level.storage.loot.BuiltInLootTables.EMPTY)) continue;
            if (block.getDescriptionId().matches(".*(astral|voidstone|arcane_stone|arcanium|aetherium|convergence|pedestal|starbloom|twilight|crystal).*"))
                check(server.getLootData().getLootTable(block.getLootTable()) != net.minecraft.world.level.storage.loot.LootTable.EMPTY, "no loot table for " + id);
        }
        BlockState sign = BeyondBlocks.ASTRAL_SIGN.get().defaultBlockState();
        helper.setBlock(new BlockPos(5, 1, 5), Blocks.STONE);
        helper.setBlock(new BlockPos(5, 2, 5), sign);
        check(helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(5, 2, 5))) instanceof net.minecraft.world.level.block.entity.SignBlockEntity, "the sign holds no text");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void saplingAndGrass(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) helper.setBlock(x, 1, z, Blocks.DIRT);
        BlockPos pos = helper.absolutePos(new BlockPos(12, 2, 12));
        boolean grown = false;
        for (int i = 0; i < 40 && !grown; i++) {
            level.setBlockAndUpdate(pos, BeyondBlocks.ASTRAL_SAPLING.get().defaultBlockState().setValue(net.minecraft.world.level.block.SaplingBlock.STAGE, 1));
            BeyondBlocks.ASTRAL_SAPLING.get().advanceTree(level, pos, level.getBlockState(pos), level.random);
            grown = level.getBlockState(pos).is(BeyondBlocks.ASTRAL_LOG.get());
        }
        check(grown, "the sapling does not grow in the Overworld");
        int height = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-8, 0, -8), pos.offset(8, 24, 8))) if (level.getBlockState(p).is(BeyondBlocks.ASTRAL_LOG.get())) height = Math.max(height, p.getY() - pos.getY() + 1);
        check(height >= 6 && height <= 17, "the tree is " + height + " tall");

        helper.setBlock(new BlockPos(2, 2, 2), BeyondBlocks.ARCANE_GRASS_BLOCK.get());
        BlockPos grass = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(grass.above(), Blocks.STONE.defaultBlockState());
        level.getBlockState(grass).randomTick(level, grass, level.random);
        check(level.getBlockState(grass).is(BeyondBlocks.ASTRAL_SOIL.get()), "arcane grass survives under stone");
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void discovery(GameTestHelper helper) {
        ServerPlayer player = visitor(helper);
        var magic = MagicCapability.get(player);
        check(!magic.knowsBeyond(), "the chapter is known from the start");
        check(!magic.discoverHeart("primordial_core") && !magic.discoverHeart("primordial_core") && !magic.discoverHeart("radiant_core"), "two hearts are not enough");
        check(magic.discoverHeart("soul_core") && magic.knowsBeyond(), "three hearts reveal nothing");
        var copy = new com.ancientarcana.magic.PlayerMagic();
        copy.load(magic.save());
        check(copy.knowsBeyond(), "the discovery is not saved");
        player.discard();
        helper.succeed();
    }

    /** The plan has what the specification asks for. */
    @GameTest(template = ARENA)
    public static void plan(GameTestHelper helper) {
        for (var count : java.util.Map.of(Kind.ALTAR, 1, Kind.PEDESTAL, 3, Kind.RUNE, 8, Kind.PILLAR, 8, Kind.SLAB, 4).entrySet()) check(CIRCLE.count(count.getKey()) == count.getValue(), "wrong number of " + count.getKey());
        check(CIRCLE.parts().stream().filter(p -> p.offset().getY() == -2).count() == 109, "the foundation is wrong");
        check(CIRCLE.parts().stream().filter(p -> p.offset().getY() == -1).count() == 69, "the platform is wrong");
        check(CIRCLE.parts().size() == 109 + 69 + 16 && CIRCLE.interior().size() == 12, "the plan is wrong");
        check(FRAME.count(Kind.STONE) == 18 && FRAME.parts().size() == 19 && FRAME.interior().size() == 12, "the plan of the old frames is wrong");
        helper.succeed();
    }
}
