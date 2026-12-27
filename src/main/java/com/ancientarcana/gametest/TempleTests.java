package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.SealBlock;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.entity.ElementalBolt;
import com.ancientarcana.entity.ElementalCreature;
import com.ancientarcana.entity.ThePrimordial;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.worldgen.ElementalTemplePiece;
import com.ancientarcana.worldgen.TempleLayout;
import com.ancientarcana.worldgen.TempleMaze;
import com.ancientarcana.worldgen.TempleSeals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.ancientarcana.gametest.AncientArcanaTests.*;

/** The Elemental Temple, its creatures, materials and weapons. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TempleTests {
    // ------------------------------------------------------------------ structure

    /** Everywhere a player without magic, tools or blocks can get by walking, falling, climbing and plain jumps. */
    static Set<BlockPos> explore(ServerLevel level, List<BoundingBox> parts, BlockPos start) {
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> open = new ArrayDeque<>();
        open.add(start);
        seen.add(start);
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            List<BlockPos> next = new ArrayList<>();
            if (!grounded(level, at)) {
                next.add(at.below());
            } else {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    next.add(at.relative(dir));
                    boolean jump = free(level, at.above(2));
                    if (jump) next.add(at.relative(dir).above());
                    // Jumps over one or two missing blocks, climbing at most one over a single gap
                    for (int far = 1; jump && far <= 3; far++) {
                        BlockPos over = at.relative(dir, far);
                        if (!free(level, over) || !free(level, over.above()) || !free(level, over.above(2))) {
                            break;
                        }
                        if (far > 1) next.add(over);
                        if (far < 2) next.add(over.relative(dir).above());
                    }
                }
                if (level.getBlockState(at).is(Blocks.LADDER)) next.add(at.above());
                if (level.getBlockState(at.below()).is(Blocks.LADDER)) next.add(at.below());
            }
            for (BlockPos p : next) {
                if (parts.stream().noneMatch(b -> b.isInside(p)) || !free(level, p) || !free(level, p.above())) continue;
                if (seen.add(p)) open.add(p);
            }
        }
        return seen;
    }

    static boolean free(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(Blocks.LADDER) || state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    static boolean grounded(ServerLevel level, BlockPos pos) { return !free(level, pos.below()) || level.getBlockState(pos).is(Blocks.LADDER) || level.getBlockState(pos.below()).is(Blocks.LADDER); }

    /** The light is computed on another thread, and the ticks of a test do not wait for it. */
    static void awaitShade(ServerLevel level, BlockPos indoors) {
        var engine = level.getChunkSource().getLightEngine();
        for (int i = 0; i < 4000 && level.canSeeSky(indoors); i++) {
            engine.tryScheduleUpdate();
            try {
                Thread.sleep(5);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    static boolean near(Set<BlockPos> reached, BlockPos target) {
        return BlockPos.betweenClosedStream(target.offset(-2, -2, -2), target.offset(2, 1, 2)).anyMatch(reached::contains);
    }

    private static final net.minecraft.server.level.TicketType<ChunkPos> HOLD = net.minecraft.server.level.TicketType.create("ancientarcana_test", java.util.Comparator.comparingLong(ChunkPos::toLong));

    /** Chunks that hold a building, kept loaded with everything in them, or let go. */
    static List<ChunkPos> hold(ServerLevel level, AABB area, boolean held) {
        List<ChunkPos> chunks = new ArrayList<>(ChunkPos.rangeClosed(new ChunkPos(BlockPos.containing(area.minX, 0, area.minZ)), new ChunkPos(BlockPos.containing(area.maxX, 0, area.maxZ))).toList());
        for (ChunkPos chunk : chunks) {
            if (held) level.getChunkSource().addRegionTicket(HOLD, chunk, 2, chunk);
            else level.getChunkSource().removeRegionTicket(HOLD, chunk, 2, chunk);
        }
        // Until then creatures put in them are not found.
        while (held && !chunks.stream().allMatch(chunk -> level.isPositionEntityTicking(chunk.getMiddleBlockPosition(0)))) if (!level.getChunkSource().pollTask()) Thread.onSpinWait();
        return chunks;
    }

    private static AABB build(ServerLevel level, TempleLayout layout, List<BoundingBox> parts) {
        AABB all = null;
        for (ElementalTemplePiece piece : ElementalTemplePiece.all(layout)) {
            BoundingBox box = piece.getBoundingBox();
            parts.add(box);
            all = all == null ? AABB.of(box) : all.minmax(AABB.of(box));
        }
        // Chunk by chunk, as in the world, so that a dependency between chunks would show.
        List<ChunkPos> chunks = hold(level, all, true);
        java.util.Collections.shuffle(chunks, new java.util.Random(layout.seed()));
        for (ChunkPos chunk : chunks) {
            BoundingBox box = new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(), chunk.getMaxBlockX(), level.getMaxBuildHeight() - 1, chunk.getMaxBlockZ());
            for (ElementalTemplePiece piece : ElementalTemplePiece.all(layout)) {
                if (piece.getBoundingBox().intersects(box)) piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(chunk.toLong()), box, chunk, layout.hall());
            }
        }
        return all.inflate(2);
    }

    private static void checkTemple(GameTestHelper helper, long seed, int flights) {
        ServerLevel level = helper.getLevel();
        TempleLayout layout = new TempleLayout(helper.absolutePos(BlockPos.ZERO).atY(200), flights, seed);
        List<BoundingBox> parts = new ArrayList<>();
        AABB area = build(level, layout, parts);
        try {
            BlockPos start = layout.entrance().offset(5, 1, 0);
            Set<BlockPos> reached = explore(level, parts, start);
            for (Affinity affinity : Affinity.values()) {
                check(level.getBlockState(layout.seal(affinity)).getBlock() instanceof SealBlock, affinity + " seal is missing");
                check(near(reached, layout.seal(affinity)), affinity + " seal cannot be reached, seed " + seed);
            }
            check(!near(reached, layout.throne()), "The chamber is open before its time, seed " + seed);

            List<BlockPos> chests = new ArrayList<>();
            Map<String, Integer> creatures = new HashMap<>();
            for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(area.minX, area.minY, area.minZ), BlockPos.containing(area.maxX, area.maxY, area.maxZ))) {
                if (level.getBlockState(p).is(Blocks.CHEST)) chests.add(p.immutable());
            }
            List<BlockPos> hidden = chests.stream().filter(p -> Direction.Plane.HORIZONTAL.stream().map(p::relative).noneMatch(reached::contains)).toList();
            check(hidden.size() == 5, "Exactly the five secret rooms must be closed, but " + hidden.size() + " chests are, seed " + seed);
            long treasures = java.util.Arrays.stream(Affinity.values()).filter(layout::hasTreasure).count();
            check(treasures >= 1 && chests.size() == 5 * 5 + 1 + 2 * treasures, "Chests: " + chests.size() + " with " + treasures + " treasure rooms");
            for (Mob mob : level.getEntitiesOfClass(Mob.class, area, m -> m instanceof ElementalCreature)) {
                creatures.merge(mob.getType().toShortString(), 1, Integer::sum);
                check(level.noCollision(mob), mob.getType().toShortString() + " is stuck at " + mob.blockPosition().subtract(layout.hall()) + ", seed " + seed);
            }
            check(creatures.getOrDefault("the_primordial", 0) == 1 && creatures.getOrDefault("ancient_elemental_guardian", 0) == 12
                    && creatures.getOrDefault("elemental_golem", 0) == 2 && creatures.getOrDefault("storm_wisp", 0) == 5, "Creatures: " + creatures);

            // Four seals are not enough. A broken seal counts as released.
            for (Affinity affinity : Affinity.values()) {
                check(!level.getBlockState(layout.gate().get(7)).isAir(), "The gate opened early");
                if (affinity == Affinity.AIR) level.removeBlock(layout.seal(affinity), false);
                else level.setBlockAndUpdate(layout.seal(affinity), level.getBlockState(layout.seal(affinity)).setValue(SealBlock.ACTIVE, true));
                TempleSeals.update(level, layout, null);
                check(level.getBlockState(layout.symbol(affinity)).is(ModBlocks.ELEMENTAL_BRAZIER.get()), "The symbol did not light");
            }
            check(near(explore(level, parts, start), layout.throne()), "The boss cannot be reached with the gate open, seed " + seed);
            check(explore(level, parts, layout.throne()).contains(start), "There is no way back from the chamber, seed " + seed);
        } finally {
            level.getEntitiesOfClass(Entity.class, area, e -> !(e instanceof ServerPlayer)).forEach(Entity::discard);
            for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(area.minX, area.minY, area.minZ), BlockPos.containing(area.maxX, area.maxY, area.maxZ))) {
                if (level.getBlockState(p).isAir()) continue;
                if (level.getBlockEntity(p) instanceof ChestBlockEntity chest) chest.setLootTable(null, 0);
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            level.getEntitiesOfClass(Entity.class, area, e -> !(e instanceof ServerPlayer)).forEach(Entity::discard);
            hold(level, area.inflate(-2), false);
        }
        helper.succeed();
    }

    // One at a time: they share the same place in the sky.
    @GameTest(template = ARENA, batch = "temple1") public static void templeCanBeExplored(GameTestHelper helper) { checkTemple(helper, 12345, 9); }
    @GameTest(template = ARENA, batch = "temple2") public static void templeCanBeExploredAgain(GameTestHelper helper) { checkTemple(helper, -987654321012L, 10); }
    @GameTest(template = ARENA, batch = "temple3") public static void templeCanBeExploredOnceMore(GameTestHelper helper) { checkTemple(helper, 77, 11); }

    /** Every labyrinth can be crossed, never in a straight line, and they do differ. */
    @GameTest(template = ARENA)
    public static void mazesAreWinding(GameTestHelper helper) {
        for (Affinity affinity : Affinity.values()) {
            Set<String> shapes = new HashSet<>();
            for (long seed = 0; seed < 200; seed++) {
                TempleMaze maze = new TempleMaze(new TempleLayout(BlockPos.ZERO, 9, seed * 7919 - 500000), affinity);
                check(maze.stepsToSeal() >= 15, affinity + " takes only " + maze.stepsToSeal() + " cells, seed " + seed);
                shapes.add(maze.toString());
            }
            check(shapes.size() > 190, "Only " + shapes.size() + " different labyrinths of " + affinity);
        }
        helper.succeed();
    }

    /** Asks the real generator for temples, the way /locate does. */
    @GameTest(template = ARENA, batch = "temple4", timeoutTicks = 400)
    public static void templeFindsPlacesInTheWorld(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(TempleSeals.TEMPLE);
        check(structure != null, "The structure is not registered");
        var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(AncientArcana.id("elemental_temples"));
        check(set != null && set.structures().get(0).structure().value() == structure, "The structure set is wrong");
        var source = level.getServer().overworld().getChunkSource();
        // The usual overworld, whatever world the tests run in
        var preset = level.registryAccess().registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.NORMAL);
        var generator = preset.value().createWorldDimensions().overworld();
        var settings = level.registryAccess().registryOrThrow(Registries.NOISE_SETTINGS).getOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.OVERWORLD);
        var random = net.minecraft.world.level.levelgen.RandomState.create(settings, level.registryAccess().lookupOrThrow(Registries.NOISE), 42);
        int found = 0, tried = 100;
        for (int i = 0; i < tried; i++) {
            ChunkPos chunk = new ChunkPos((i % 10 - 5) * 36, (i / 10 - 5) * 36);
            var start = structure.generate(level.registryAccess(), generator, generator.getBiomeSource(), random, level.getStructureManager(), 42, chunk, 0, level, structure.biomes()::contains);
            if (!start.isValid()) continue;
            found++;
            for (var piece : start.getPieces()) {
                BoundingBox box = piece.getBoundingBox();
                check(box.minY() > level.getMinBuildHeight() + 4, "Too deep: " + box);
                check(Math.abs(SectionDistance.of(box.minX(), chunk.x)) <= 8 && Math.abs(SectionDistance.of(box.maxX(), chunk.x)) <= 8
                        && Math.abs(SectionDistance.of(box.minZ(), chunk.z)) <= 8 && Math.abs(SectionDistance.of(box.maxZ(), chunk.z)) <= 8, "Farther than structures may reach: " + box);
            }
        }
        org.slf4j.LoggerFactory.getLogger(TempleTests.class).info("Elemental Temple: {} of {} candidate places are suitable", found, tried);
        check(found >= tried / 5, "Only " + found + " of " + tried + " places are suitable");
        helper.succeed();
    }

    static final class SectionDistance {
        static int of(int block, int chunk) { return (block >> 4) - chunk; }
    }

    /** The list of the structure file, seen through the wings. */
    @GameTest(template = ARENA, batch = "temple5")
    public static void creaturesLiveInTheirWings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TempleLayout layout = new TempleLayout(helper.absolutePos(BlockPos.ZERO).atY(200), 9, 5);
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(TempleSeals.TEMPLE);
        ChunkPos origin = new ChunkPos(layout.hall());
        var pieces = new net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer(List.copyOf(ElementalTemplePiece.all(layout)));
        level.getChunk(origin.x, origin.z).setStartForStructure(structure, new net.minecraft.world.level.levelgen.structure.StructureStart(structure, origin, 0, pieces));
        Map<BlockPos, Set<String>> expected = new HashMap<>();
        for (Affinity a : Affinity.values()) expected.put(layout.seal(a), Set.of(a.wisp + "_wisp", a == Affinity.EARTH ? "elemental_golem" : "ancient_elemental_guardian"));
        expected.put(layout.hall().above(2), Set.of("fire_wisp", "frost_wisp", "wind_wisp", "earth_wisp", "storm_wisp", "ancient_elemental_guardian", "elemental_golem"));
        expected.put(layout.throne(), Set.of());
        expected.put(layout.entrance().above(), Set.of());
        try {
            expected.forEach((pos, types) -> {
                level.getChunkAt(pos).addReferenceForStructure(structure, origin.toLong());
                var category = net.minecraft.world.entity.MobCategory.MONSTER;
                var list = net.minecraftforge.event.ForgeEventFactory.getPotentialSpawns(level, category, pos,
                        level.getChunkSource().getGenerator().getMobsAt(level.getBiome(pos), level.structureManager(), category, pos));
                Set<String> found = new HashSet<>();
                list.unwrap().forEach(data -> found.add(data.type.toShortString()));
                check(found.equals(types), "At " + pos.subtract(layout.hall()) + ": " + found);
            });
        } finally {
            expected.keySet().forEach(pos -> level.getChunkAt(pos).setAllReferences(Map.of()));
            level.getChunk(origin.x, origin.z).setAllStarts(Map.of());
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ loot and recipes

    static List<ItemStack> roll(ServerLevel level, String table, long seed) {
        var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        return level.getServer().getLootData().getLootTable(AncientArcana.id(table)).getRandomItems(params, seed);
    }

    static void chance(ServerLevel level, String table, Item item, double expected, int min, int max) {
        RandomSource seeds = RandomSource.create(table.hashCode());
        int rolls = 3000, found = 0;
        for (int i = 0; i < rolls; i++) {
            int count = roll(level, table, seeds.nextLong()).stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
            if (count == 0) continue;
            found++;
            check(count >= min && count <= max, table + " gave " + count + " " + item);
        }
        check(Math.abs((double) found / rolls - expected) < 0.04, table + " gives " + item + " with chance " + (double) found / rolls);
    }

    @GameTest(template = ARENA)
    public static void creatureAndChestLoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Item essence = ModItems.ELEMENTAL_ESSENCE.get(), fragment = ModItems.ELEMENTAL_FRAGMENT.get();
        for (Affinity a : Affinity.values()) {
            Item pure = ModItems.ESSENCES.get(a).get();
            chance(level, "entities/" + a.wisp + "_wisp", essence, 0.40, 1, 1);
            chance(level, "entities/" + a.wisp + "_wisp", pure, 0.15, 1, 1);
            chance(level, "entities/the_primordial", pure, 1, 1, 3);
            chance(level, "chests/elemental_temple/" + a.getSerializedName(), fragment, 0.15, 1, 1);
            chance(level, "chests/elemental_temple/secret_" + a.getSerializedName(), fragment, 0.6, 1, 1);
            chance(level, "chests/elemental_temple/treasure_" + a.getSerializedName(), pure, 1, 1, 3);
        }
        chance(level, "entities/ancient_elemental_guardian", essence, 1, 1, 3);
        chance(level, "entities/ancient_elemental_guardian", fragment, 0.08, 1, 1);
        chance(level, "entities/ancient_elemental_guardian", Items.IRON_INGOT, 0.30, 1, 3);
        chance(level, "entities/elemental_golem", essence, 1, 2, 4);
        chance(level, "entities/elemental_golem", fragment, 0.20, 1, 1);
        chance(level, "entities/elemental_golem", ModItems.ELEMENTAL_CRYSTAL.get(), 0.05, 1, 1);
        chance(level, "entities/the_primordial", ModItems.PRIMORDIAL_CORE.get(), 1, 1, 1);
        chance(level, "entities/the_primordial", essence, 1, 8, 16);
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void recipesNeverUseTheCore(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        ItemStack core = new ItemStack(ModItems.PRIMORDIAL_CORE.get());
        for (String id : List.of("elemental_crystal", "primordial_offering", "flamebrand", "frostfang", "gale_edge", "earthshatter", "stormcaller",
                "elemental_helmet", "elemental_chestplate", "elemental_leggings", "elemental_boots")) {
            var recipe = recipes.byKey(AncientArcana.id(id)).orElse(null);
            check(recipe != null && recipe.getIngredients().size() == 9, "The grimoire cannot show the recipe of " + id);
            check(recipe.getResultItem(helper.getLevel().registryAccess()).is(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(AncientArcana.id(id))), "Result of " + id);
        }
        check(recipes.getRecipes().stream().allMatch(r -> r.getId().getPath().equals("godslayer") || r.getIngredients().stream().noneMatch(i -> i.test(core))), "Something consumes the Primordial Core");
        helper.succeed();
    }

    // ------------------------------------------------------------------ weapons

    private static Mob target(GameTestHelper helper, double x, double z) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, (float) x, 2, (float) z);
        mob.setHealth(mob.getMaxHealth());
        mob.setOnGround(true);
        return mob;
    }

    private static Mob husk(GameTestHelper helper, float x, float z) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, x, 2, z);
        mob.setOnGround(true);
        return mob;
    }

    static void wield(ServerPlayer player, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        player.getCooldowns().removeCooldown(item);
        rest(player);
    }

    /** Lets the attack recharge. */
    static void rest(ServerPlayer player) { for (int i = 0; i < 40; i++) player.doTick(); }

    @GameTest(template = ARENA)
    public static void flamebrandAndFrostfang(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob golem = target(helper, 5.5, 12.5), bystander = husk(helper, 6.5f, 13.5f);
        wield(player, ModItems.FLAMEBRAND.get());
        for (int i = 0; i < 4; i++) {
            golem.invulnerableTime = 0;
            player.attack(golem);
            rest(player);
        }
        check(golem.isOnFire(), "Flamebrand did not ignite");
        check(bystander.getHealth() == bystander.getMaxHealth(), "The heat burst early");
        golem.invulnerableTime = 0;
        player.attack(golem);
        check(bystander.getHealth() < bystander.getMaxHealth(), "The fifth blow did not burst");

        Mob victim = husk(helper, 5.5f, 11.5f);
        victim.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        victim.setHealth(200);
        wield(player, ModItems.FROSTFANG.get());
        for (int i = 1; i <= 4; i++) {
            check(!victim.hasEffect(ModEffects.FROZEN.get()), "Frozen by blow " + (i - 1));
            victim.invulnerableTime = 0;
            player.attack(victim);
            if (i < 4) check(victim.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == i - 1, "Chill after blow " + i);
            rest(player);
        }
        check(victim.hasEffect(ModEffects.FROZEN.get()), "The fourth blow did not freeze");

        // Uncharged blows have no special effect.
        Mob other = husk(helper, 5.5f, 13.5f);
        player.attack(victim);
        other.invulnerableTime = 0;
        player.attack(other);
        check(!other.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "A weak blow chilled");
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void galeEarthshatterAndStormcaller(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerLevel level = helper.getLevel();
        wield(player, ModItems.GALE_EDGE.get());
        player.setDeltaMovement(Vec3.ZERO);
        ModItems.GALE_EDGE.get().use(level, player, InteractionHand.MAIN_HAND);
        check(player.getDeltaMovement().x > 1 && player.getCooldowns().isOnCooldown(ModItems.GALE_EDGE.get()), "Gale Edge did not dash");
        player.setDeltaMovement(Vec3.ZERO);

        Mob near = husk(helper, 5.5f, 12.5f), villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, 4.5f, 2, 13.5f);
        villager.setOnGround(true);
        wield(player, ModItems.EARTHSHATTER.get());
        player.setOnGround(true);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        ModItems.EARTHSHATTER.get().use(level, player, InteractionHand.MAIN_HAND);
        check(near.getHealth() == near.getMaxHealth(), "Earthshatter slammed with one hand");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        ModItems.EARTHSHATTER.get().use(level, player, InteractionHand.MAIN_HAND);
        check(near.getHealth() < near.getMaxHealth() && near.getDeltaMovement().y > 0.3, "Earthshatter did not slam");
        check(villager.getHealth() == villager.getMaxHealth(), "The slam hurt a villager");
        near.discard();

        Mob first = husk(helper, 6.5f, 12.5f), second = husk(helper, 8.5f, 13.5f), third = husk(helper, 8.5f, 11.5f), far = husk(helper, 16.5f, 12.5f);
        wield(player, ModItems.STORMCALLER.get());
        check(player.getEntityReach() > 4, "Stormcaller has no reach");
        player.attack(first);
        check(second.getHealth() < 20 && third.getHealth() < 20 && far.getHealth() == 20, "The arcs did not find their targets");
        first.setHealth(20);
        ModItems.STORMCALLER.get().use(level, player, InteractionHand.MAIN_HAND);
        check(first.getHealth() < 20, "The thrust missed");
        finish(helper, player);
    }

    // ------------------------------------------------------------------ creatures

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void wispsShootTheirElement(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        LivingEntity shooter = ModEntities.WISPS.get(Affinity.ICE).get().create(helper.getLevel());
        shooter.setPos(helper.absoluteVec(new Vec3(9.5, 3, 12.5)));
        Mob ally = helper.spawnWithNoFreeWill(ModEntities.GUARDIAN.get(), 7.5f, 2, 12.5f), victim = husk(helper, 5.5f, 12.5f);
        for (Affinity a : new Affinity[]{Affinity.ICE, Affinity.FIRE}) {
            ElementalBolt bolt = new ElementalBolt(shooter, a, 3);
            bolt.shoot(-1, -0.05, 0, 0.9f, 0);
            helper.getLevel().addFreshEntity(bolt);
        }
        helper.runAfterDelay(15, () -> {
            check(ally.getHealth() == ally.getMaxHealth(), "The bolt hit another creature of the temple");
            check(victim.getHealth() < victim.getMaxHealth() && victim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "The bolt did not reach its target");
            finish(helper, player);
        });
    }

    /** A living player is attacked by every creature without errors, and the boss fights, changes and dies as it should. */
    @GameTest(template = ARENA, timeoutTicks = 700, batch = "boss")
    public static void theBossFights(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        ThePrimordial boss = helper.spawn(ModEntities.PRIMORDIAL.get(), 14, 2, 12);
        Mob wisp = helper.spawn(ModEntities.WISPS.get(Affinity.LIGHTNING).get(), 10, 4, 6), golem = helper.spawn(ModEntities.GOLEM.get(), 12, 2, 18);
        Set<Affinity> shown = new HashSet<>();
        helper.onEachTick(() -> {
            shown.add(boss.affinity());
            player.doTick(); // without a client nobody else moves this player's timers
            // The arena of the tests has no walls to stop whoever is thrown back.
            Vec3 middle = helper.absoluteVec(new Vec3(6, 2, 12));
            if (player.distanceToSqr(middle) > 81) player.teleportTo(middle.x, middle.y, middle.z);
        });
        helper.runAfterDelay(620, () -> {
            check(boss.isAlive() && boss.getTarget() == player, "The boss lost interest");
            check(shown.size() >= 2, "The boss never changed affinity");
            check(player.getHealth() < 940, "The fight was harmless: " + player.getHealth());
            check(wisp.isAlive() && golem.isAlive(), "The creatures hurt each other: " + wisp + " " + wisp.getRemovalReason() + " " + wisp.getLastDamageSource() + ", " + golem + " " + golem.getRemovalReason() + " " + golem.getLastDamageSource() + ", started at " + helper.absolutePos(BlockPos.ZERO));
            float before = boss.getHealth();
            for (Affinity a : Affinity.values()) {
                boss.setAffinity(a);
                boss.invulnerableTime = 0;
                float health = boss.getHealth();
                boss.hurt(com.ancientarcana.magic.Targeting.damage(a.element, player, player), 10);
                check(boss.getHealth() < health, "Immune to " + a);
            }
            check(before > boss.getHealth(), "No damage");
            boss.invulnerableTime = 0;
            boss.hurt(player.damageSources().playerAttack(player), 10000);
            check(boss.isDeadOrDying(), "The boss does not die");
            wisp.discard();
            golem.discard();
            int cores = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, boss.getBoundingBox().inflate(6), e -> e.getItem().is(ModItems.PRIMORDIAL_CORE.get())).size();
            check(cores == 1, "Cores dropped: " + cores);
            boss.discard();
            finish(helper, player);
        });
    }

    /** Two chambers: each altar only knows its own boss. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "altar")
    public static void theAltarBringsTheBossBack(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerLevel level = helper.getLevel();
        BlockPos here = helper.absolutePos(new BlockPos(5, 2, 5)), there = helper.absolutePos(new BlockPos(16, 2, 16));
        ThePrimordial first = settled(level, here), second = settled(level, there), stray = helper.spawn(ModEntities.PRIMORDIAL.get(), 5, 2, 16);
        check(!altar(level, here) && !altar(level, there), "An altar appeared too early");
        BlockPos fell = stray.blockPosition();
        stray.kill();
        check(!altar(level, fell), "A boss without a temple left an altar");
        // It appears at the center of the chamber, not where the boss falls.
        first.setPos(first.getX() + 3, first.getY(), first.getZ());
        first.hurt(player.damageSources().playerAttack(player), 100000);
        check(altar(level, here) && !altar(level, there), "The altar must appear only for the dead boss");
        first.discard();

        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(here), Direction.UP, here, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PRIMORDIAL_CORE.get()));
        level.getBlockState(here).use(level, player, InteractionHand.MAIN_HAND, hit);
        check(altar(level, here), "The altar took something else");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PRIMORDIAL_OFFERING.get(), 2));
        level.getBlockState(here).use(level, player, InteractionHand.MAIN_HAND, hit);
        check(!altar(level, here) && player.getMainHandItem().getCount() == 1, "The offering was not taken");
        ThePrimordial reborn = level.getEntitiesOfClass(ThePrimordial.class, new AABB(here).inflate(1)).stream().filter(b -> b.isAlive() && b != second).findFirst().orElse(null);
        check(reborn != null && reborn.isRising(), "The boss did not return");
        reborn.hurt(player.damageSources().playerAttack(player), 50);
        check(reborn.getHealth() == reborn.getMaxHealth(), "It can be hurt while it rises");

        // Leaving in the middle of it must not lose anything.
        var saved = new net.minecraft.nbt.CompoundTag();
        reborn.saveWithoutId(saved);
        ThePrimordial loaded = ModEntities.PRIMORDIAL.get().create(level);
        loaded.load(saved);
        check(loaded.isRising(), "The rebirth is not saved");
        helper.runAfterDelay(ThePrimordial.REBIRTH_TICKS + 10, () -> {
            check(!reborn.isRising() && reborn.isAlive() && second.isAlive(), "The rebirth did not end");
            reborn.invulnerableTime = 0;
            reborn.hurt(player.damageSources().playerAttack(player), 100000);
            check(altar(level, here) && !altar(level, there), "The altar must return after the second defeat");
            reborn.discard();
            second.discard();
            stray.discard();
            level.removeBlock(here, false);
            finish(helper, player);
        });
    }

    private static boolean altar(ServerLevel level, BlockPos pos) { return level.getBlockState(pos).is(ModBlocks.PRIMORDIAL_ALTAR.get()); }

    private static ThePrimordial settled(ServerLevel level, BlockPos throne) {
        ThePrimordial boss = ModEntities.PRIMORDIAL.get().create(level);
        boss.settle(throne);
        level.addFreshEntity(boss);
        return boss;
    }

    /** The bar depends on the distance only: not on the health, nor on whether the boss has a target. */
    @GameTest(template = ARENA, timeoutTicks = 500, batch = "bar")
    public static void theBossBarStays(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE); // never a target
        ThePrimordial boss = settled(helper.getLevel(), helper.absolutePos(new BlockPos(14, 2, 12)));
        int[] ticks = {0};
        helper.onEachTick(() -> {
            // From full health to almost none, for longer than the boss takes to forget
            int tick = ++ticks[0];
            if (tick < 20 || tick > 400) return; // until the boss is known to the player
            float health = boss.getMaxHealth() * (1 - tick / 401f);
            check(tick == 20 || boss.getHealth() <= health + 2, "It healed in the middle of the fight");
            boss.setHealth(health);
            check(boss.getTarget() == null && boss.showsBarTo(player), "The bar vanished at " + health + " after " + tick + " ticks");
        });
        helper.runAfterDelay(405, () -> {
            Vec3 at = player.position();
            player.setPos(at.x, at.y + 27, at.z);
        });
        helper.runAfterDelay(410, () -> {
            check(!boss.showsBarTo(player), "The bar is seen from the hall");
            player.setPos(player.getX(), player.getY() - 27, player.getZ());
        });
        helper.runAfterDelay(415, () -> {
            check(boss.showsBarTo(player), "The bar did not come back");
            boss.discard();
            finish(helper, player);
        });
    }
}
