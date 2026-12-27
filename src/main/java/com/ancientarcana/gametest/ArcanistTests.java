package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.ArcaneEcho;
import com.ancientarcana.entity.FirstArcanist;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SupremeArts;
import com.ancientarcana.registry.CitadelBlocks;
import com.ancientarcana.registry.ModAdvancements;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.worldgen.CitadelData;
import com.ancientarcana.worldgen.CitadelLayout;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;

import static com.ancientarcana.gametest.AncientArcanaTests.*;

/** The First Arcanist, its two reserves, its attacks, and the throne that brings it back. Its reach is long, so every test has the world for itself. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArcanistTests {
    private static final String ARENA = "gametest/arena";

    private ArcanistTests() {}

    private static FirstArcanist boss(GameTestHelper helper, double x) {
        FirstArcanist boss = ModEntities.FIRST_ARCANIST.get().create(helper.getLevel());
        Vec3 at = helper.absoluteVec(new Vec3(x, 2, 12.5));
        boss.moveTo(at.x, at.y, at.z, 90, 0);
        helper.getLevel().addFreshEntity(boss);
        return boss;
    }

    private static void wound(LivingEntity entity, float amount) {
        entity.invulnerableTime = 0;
        entity.hurt(entity.damageSources().magic(), amount);
    }

    private static int dropped(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(new BlockPos(12, 2, 12))).inflate(40)).stream().filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static void clean(GameTestHelper helper) {
        helper.getLevel().getEntitiesOfClass(Entity.class, new AABB(helper.absolutePos(new BlockPos(12, 2, 12))).inflate(60), e -> !(e instanceof ServerPlayer)).forEach(Entity::discard);
    }

    // ------------------------------------------------------------------ reserves

    @GameTest(template = ARENA, batch = "arcanist_reserves", timeoutTicks = 400)
    public static void arcanistHasTwoReserves(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerLevel level = helper.getLevel();
        clean(helper);
        FirstArcanist boss = boss(helper, 13.5);
        boss.setNoAi(true);
        near(boss.getMaxHealth(), 1000, "health of a reserve");
        near(boss.getAttributeValue(Attributes.ARMOR), 24, "armor");
        near(boss.getAttributeValue(Attributes.ARMOR_TOUGHNESS), 12, "toughness");
        near(boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * 100, 45, "knockback resistance");
        check(boss.getBbHeight() >= 2.8 && boss.getBbHeight() <= 3.2, "Height " + boss.getBbHeight());
        check(boss.getMobType() != MobType.UNDEAD && !boss.isInvulnerable(), "Undead or invulnerable");
        UUID id = boss.getUUID();
        wound(boss, 400);
        near(boss.getHealth(), 600, "after 400");
        check(!boss.isUnbound(), "It changed too soon");
        // What is left of the blow goes on to the second reserve.
        wound(boss, 900);
        near(boss.getHealth(), 700, "after 900 more");
        check(boss.isAlive() && boss.isUnbound() && boss.getUUID().equals(id) && boss.barName().getString().contains("Unbound"), "No second phase: " + boss.barName().getString());
        check(dropped(helper, ModItems.HEART_OF_THE_FIRST_ARCANIST.get()) == 0, "It left something already");
        boss.setHealth(1000);
        check(boss.isUnbound(), "It went back");
        boss.setHealth(640);

        // Saved and loaded
        CompoundTag tag = boss.saveWithoutId(new CompoundTag());
        boss.discard();
        FirstArcanist again = ModEntities.FIRST_ARCANIST.get().create(level);
        again.load(tag);
        near(again.getHealth(), 640, "health after loading");
        check(again.isUnbound() && again.barName().getString().contains("Unbound") && again.isNoAi(), "The phase was not saved");
        level.addFreshEntity(again);
        near(again.getHealth(), 640, "health back in the world");
        // The end of the second is the end, and an explosion is as good as any.
        again.setHealth(1);
        BlockPos at = again.blockPosition();
        again.invulnerableTime = 0;
        level.explode(null, at.getX() + 2, at.getY() + 1, at.getZ() + 0.5, 4, Level.ExplosionInteraction.NONE);
        check(again.isDeadOrDying(), "An explosion does not kill it: " + again.getHealth());

        // One great blow goes through both
        FirstArcanist other = boss(helper, 18.5);
        other.setNoAi(true);
        wound(other, 5000);
        check(other.isDeadOrDying() && other.isUnbound(), "It survived 5000: " + other.getHealth());
        FirstArcanist third = boss(helper, 8.5);
        third.kill();
        check(third.isDeadOrDying(), "/kill does not kill it: " + third.getHealth());
        helper.runAfterDelay(30, () -> {
            check(again.isRemoved() && other.isRemoved() && third.isRemoved(), "They are still there");
            check(dropped(helper, ModItems.HEART_OF_THE_FIRST_ARCANIST.get()) == 3, "Hearts of three: " + dropped(helper, ModItems.HEART_OF_THE_FIRST_ARCANIST.get()));
            int essence = dropped(helper, ModItems.ARCANE_ESSENCE.get()), alloy = dropped(helper, ModItems.CONVERGENT_ALLOY.get());
            check(essence >= 60 && essence <= 96 && alloy >= 6 && alloy <= 12, "Essence " + essence + ", alloy " + alloy);
            check(dropped(helper, ModItems.GODSLAYER.get()) == 0, "It left its sword");
            int experience = level.getEntitiesOfClass(ExperienceOrb.class, new AABB(at).inflate(40)).stream().mapToInt(o -> {
                CompoundTag orb = new CompoundTag();
                o.addAdditionalSaveData(orb);
                return orb.getShort("Value") * Math.max(1, orb.getInt("Count"));
            }).sum();
            check(experience > 0, "No experience although nobody killed them");
            clean(helper);
            finish(helper, player);
        });
    }

    // ------------------------------------------------------------------ attacks

    @GameTest(template = ARENA, batch = "arcanist_attacks", timeoutTicks = 3000)
    public static void arcanistAttacks(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setGameMode(GameType.SPECTATOR);
        clean(helper);
        FirstArcanist boss = boss(helper, 13.5);
        LivingEntity victim = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 10.5f, 2, 12.5f);
        victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
        victim.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        double[] distance = {3};
        helper.onEachTick(() -> {
            if (!boss.isAlive()) return;
            boss.setTarget(victim);
            boss.pause();
            Vec3 at = helper.absoluteVec(new Vec3(13.5, 2, 12.5)), there = helper.absoluteVec(new Vec3(13.5 - distance[0], 2, 12.5));
            if (boss.action() == FirstArcanist.Action.NONE) boss.setPos(at.x, at.y, at.z);
            victim.setPos(there.x, there.y, there.z);
            victim.setDeltaMovement(Vec3.ZERO);
            victim.setOnGround(true);
        });
        var sequence = helper.startSequence();
        Object[][] expected = {{FirstArcanist.Action.SLASH, 50.0}, {FirstArcanist.Action.CLEAVE, 64.0}, {FirstArcanist.Action.RUPTURE, 38.0}, {FirstArcanist.Action.EARTHBREAKER, 45.0}, {FirstArcanist.Action.VERDICT, 42.0},
                {FirstArcanist.Action.GRASP, 40.0}, {FirstArcanist.Action.PURSUIT, 36.0}, {FirstArcanist.Action.DRAIN, 48.0}, {FirstArcanist.Action.ANNIHILATION, 300.0}, {FirstArcanist.Action.JUDGEMENT, 999.0}};
        for (Object[] attack : expected) {
            FirstArcanist.Action action = (FirstArcanist.Action) attack[0];
            sequence.thenExecute(() -> {
                victim.removeAllEffects();
                victim.setHealth(1024);
                victim.invulnerableTime = 0;
                boss.setHealth(900);
                boss.begin(action);
            }).thenIdle(action == FirstArcanist.Action.JUDGEMENT ? 98 : action.warning() - 2).thenExecute(() -> near(victim.getHealth(), 1024, "health before the end of the warning of " + action))
                    .thenIdle(action == FirstArcanist.Action.JUDGEMENT ? 70 : 85 - action.warning()).thenExecute(() -> {
                double lost = 1024 - victim.getHealth();
                check(Math.abs(lost - (double) attack[1]) < 0.1, action + " dealt " + lost);
                near(boss.getHealth(), action == FirstArcanist.Action.DRAIN ? 924 : 900, "the boss after " + action);
                check(boss.action() == FirstArcanist.Action.NONE && boss.cooldown(action) > 0 && boss.cooldown(action) < action.cooldown(), action + " did not end: " + boss.action() + ", " + boss.cooldown(action));
                if (action == FirstArcanist.Action.GRASP) check(victim.hasEffect(ModEffects.CURSE.get()), "No curse");
                if (action == FirstArcanist.Action.JUDGEMENT) check(boss.cooldown(FirstArcanist.Action.ANNIHILATION) > 0, "The other supreme art is ready");
            });
        }
        // A drain that is not worth it, and one behind the barrier
        sequence.thenExecute(() -> {
            victim.setHealth(1024);
            boss.setHealth(900);
            boss.begin(FirstArcanist.Action.DRAIN);
        }).thenIdle(23).thenExecute(() -> wound(boss, 40)).thenIdle(60).thenExecute(() -> {
            check(boss.getHealth() < 865 && victim.getHealth() > 1024 - 17, "The drain was not interrupted: " + boss.getHealth() + ", " + victim.getHealth());
            boss.setHealth(900);
            boss.begin(FirstArcanist.Action.BARRIER);
        }).thenIdle(16).thenExecute(() -> {
            check(boss.hasBarrier(), "No barrier");
            wound(boss, 100);
            near(boss.getHealth(), 835, "behind the barrier");
            check(boss.hasBarrier(), "The barrier is weaker than it should");
            wound(boss, 400);
            check(!boss.hasBarrier(), "The barrier cannot be worn out");
            boss.begin(FirstArcanist.Action.RAISE);
        }).thenIdle(45).thenExecute(() -> {
            check(boss.servants().size() == 3, "Raised " + boss.servants().size());
            for (UUID id : boss.servants()) {
                ArcaneEcho servant = (ArcaneEcho) helper.getLevel().getEntity(id);
                near(servant.getMaxHealth(), 45, "health of a servant");
                near(servant.getAttributeValue(Attributes.ARMOR), 3, "armor of a servant");
            }
            wound(boss, 1000);
            check(boss.isUnbound() && boss.warning(FirstArcanist.Action.ANNIHILATION) == 36, "No second phase");
            boss.setHealth(900);
            boss.begin(FirstArcanist.Action.RAISE);
        }).thenIdle(45).thenExecute(() -> {
            check(boss.servants().size() == FirstArcanist.MAX_SERVANTS, "Servants: " + boss.servants().size());
            boss.begin(FirstArcanist.Action.RAISE);
        }).thenIdle(45).thenExecute(() -> {
            check(boss.servants().size() == FirstArcanist.MAX_SERVANTS, "Too many servants: " + boss.servants().size());
            boss.servants().forEach(id -> helper.getLevel().getEntity(id).kill());
        }).thenIdle(3).thenExecute(() -> {
            check(boss.servants().isEmpty(), "It does not forget its servants");
            victim.setHealth(1024);
            boss.begin(FirstArcanist.Action.CLEAVE);
        }).thenIdle(75).thenExecute(() -> {
            near(victim.getHealth(), 1024 - 96, "health after three cuts");
            victim.setHealth(1024);
            distance[0] = 5;
            boss.begin(FirstArcanist.Action.FROZEN);
        }).thenIdle(110).thenExecute(() -> {
            double lost = 1024 - victim.getHealth();
            check(lost >= 24 && lost <= 60 && Math.abs(lost / 12 - Math.round(lost / 12)) < 0.01 && victim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "The trail dealt " + lost);
            victim.setHealth(1024);
            boss.begin(FirstArcanist.Action.STORM);
        }).thenIdle(90).thenExecute(() -> {
            double lost = 1024 - victim.getHealth();
            check(lost >= 30 && lost <= 180 && Math.abs(lost / 30 - Math.round(lost / 30)) < 0.01, "The storm dealt " + lost);
            // Cover, distance and height
            for (int y = 2; y < 8; y++) for (int z = 0; z < 24; z++) helper.setBlock(12, y, z, Blocks.OBSIDIAN);
            victim.setHealth(1024);
            boss.begin(FirstArcanist.Action.ANNIHILATION);
        }).thenIdle(75).thenExecute(() -> {
            near(victim.getHealth(), 1024, "behind the wall after Annihilation");
            boss.begin(FirstArcanist.Action.JUDGEMENT);
        }).thenIdle(165).thenExecute(() -> {
            near(victim.getHealth(), 1024, "behind the wall after Judgement");
            check(helper.getBlockState(new BlockPos(12, 3, 12)).is(Blocks.OBSIDIAN), "The wall fell");
            boss.begin(FirstArcanist.Action.RAISE);
        }).thenIdle(45).thenExecute(() -> {
            List<Entity> servants = boss.servants().stream().map(id -> helper.getLevel().getEntity(id)).toList();
            check(!servants.isEmpty(), "No servants before the end");
            wound(boss, 100000);
            helper.runAfterDelay(5, () -> check(servants.stream().noneMatch(e -> e != null && e.isAlive()), "Its servants outlive it"));
        }).thenIdle(30).thenExecute(() -> {
            check(dropped(helper, ModItems.HEART_OF_THE_FIRST_ARCANIST.get()) == 1, "Hearts: " + dropped(helper, ModItems.HEART_OF_THE_FIRST_ARCANIST.get()));
            clean(helper);
            player.discard();
        }).thenSucceed();
    }

    /** Walls are not needed: a step aside, a totem or an angel are enough, by the rules of the game. */
    @GameTest(template = ARENA, batch = "arcanist_answers", timeoutTicks = 600)
    public static void arcanistCanBeAnswered(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        clean(helper);
        FirstArcanist boss = boss(helper, 13.5);
        master(player);
        helper.onEachTick(() -> {
            boss.pause();
            player.doTick();
        });
        Vec3 near = helper.absoluteVec(new Vec3(5.5, 2, 12.5)), aside = helper.absoluteVec(new Vec3(5.5, 2, 20.5));
        helper.startSequence().thenIdle(SPAWN).thenExecute(() -> {
            player.teleportTo(near.x, near.y, near.z);
            boss.setTarget(player);
            boss.begin(FirstArcanist.Action.ANNIHILATION);
        }).thenIdle(29).thenExecute(() -> player.teleportTo(aside.x, aside.y, aside.z)).thenIdle(45).thenExecute(() -> {
            near(player.getHealth(), 20, "health of who stepped aside after the direction was marked");
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            player.invulnerableTime = 0;
            SupremeArts.judge(level, boss, boss.position(), 999, e -> e == player);
            check(player.isAlive() && player.getOffhandItem().isEmpty() && player.getHealth() > 0, "The totem did not help");
            player.removeAllEffects();
            player.setHealth(20);
            player.invulnerableTime = 0;
            player.setXRot(90);
            check(cast(player, "guardian_angel"), "No angel");
        }).thenIdle(60).thenExecute(() -> {
            check(player.hasEffect(ModEffects.GUARDIAN_ANGEL.get()) && player.isAlive(), "The angel left already: " + player.getHealth() + ", " + player.getActiveEffects() + ", " + player.getLastDamageSource() + ", " + player.position().subtract(boss.position()));
            player.invulnerableTime = 0;
            SupremeArts.judge(level, boss, boss.position(), 999, e -> e == player);
            check(player.isAlive(), "The angel did not help: " + player.getCombatTracker().getDeathMessage().getString());
            player.removeAllEffects();
            player.setAbsorptionAmount(0);
            player.setHealth(20);
        }).thenIdle(120).thenExecute(() -> {
            // Too far, or too high. There is rock around the arena.
            player.teleportTo(aside.x, aside.y, aside.z);
            for (int z = 20; z < 54; z++) for (int y = 2; y < 5; y++) for (int x = 4; x < 7; x++) helper.setBlock(x, y, z, Blocks.AIR);
            player.invulnerableTime = 0;
            SupremeArts.judge(level, boss, player.position().add(0, 0, 31), 999, e -> e == player);
            SupremeArts.judge(level, boss, player.position().add(0, -9, 0), 999, e -> e == player);
            near(player.getHealth(), 20, "health out of reach");
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
            player.setHealth(1024);
            SupremeArts.judge(level, boss, player.position().add(0, 0, 29), 999, e -> e == player);
            near(player.getHealth(), 25, "health within reach");
            // Those who were there are remembered, whatever killed it.
            wound(boss, 100000);
            check(ModAdvancements.has(player, ModAdvancements.FIRST_ARCANIST), "No advancement");
        }).thenIdle(25).thenExecute(() -> {
            check(MagicCapability.get(player).knowsAscendance() && MagicCapability.get(player).knowsBeyond(), "The grimoire says nothing new");
            PlayerMagic copy = new PlayerMagic();
            copy.load(MagicCapability.get(player).save());
            check(copy.knowsAscendance(), "The discovery is not saved");
            clean(helper);
            player.discard();
        }).thenSucceed();
    }

    private static final int SPAWN = 65;

    // ------------------------------------------------------------------ against the others

    /** What each one does in a minute to somebody in netherite who hardly moves. Not a measure of difficulty, only of pressure. */
    @GameTest(template = ARENA, batch = "arcanist_pressure", timeoutTicks = 12000)
    public static void arcanistPressesMoreThanAnybody(GameTestHelper helper) {
        int minute = 1200;
        ServerPlayer player = player(helper);
        ServerLevel level = helper.getLevel();
        clean(helper);
        level.getServer().setDifficulty(Difficulty.HARD, true);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
        for (Item piece : List.of(Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS)) player.setItemSlot(((ArmorItem) piece).getEquipmentSlot(), new ItemStack(piece));
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) if (x == 0 || z == 0 || x == 23 || z == 23) for (int y = 2; y < 7; y++) helper.setBlock(x, y, z, Blocks.BEDROCK);
        Map<String, Double> pressure = new LinkedHashMap<>(), greatest = new LinkedHashMap<>();
        Map<String, Set<String>> used = new LinkedHashMap<>();
        Mob[] now = {null};
        String[] name = {null};
        helper.onEachTick(() -> {
            player.getInventory().armor.forEach(piece -> piece.setDamageValue(0));
            player.getFoodData().setFoodLevel(10);
            player.doTick();
            double lost = player.getMaxHealth() - player.getHealth();
            if (name[0] != null) {
                pressure.merge(name[0], lost, Double::sum);
                greatest.merge(name[0], lost, Math::max);
                if (now[0] instanceof FirstArcanist arcanist) used.computeIfAbsent(name[0], k -> new TreeSet<>()).add(arcanist.action().name());
                if (now[0] instanceof Warden warden) {
                    // Otherwise it goes back into the ground.
                    warden.increaseAngerAt(player, 100, false);
                    warden.getBrain().setMemoryWithExpiry(MemoryModuleType.DIG_COOLDOWN, Unit.INSTANCE, 1200);
                }
                now[0].setTarget(player);
                now[0].setHealth(Math.max(now[0].getHealth(), now[0].getMaxHealth() * 0.4f));
                // Somebody fights back.
                if (helper.getTick() % 40 == 0) {
                    now[0].invulnerableTime = 0;
                    now[0].hurt(player.damageSources().playerAttack(player), 10);
                }
            }
            player.setHealth(1024);
            Vec3 middle = helper.absoluteVec(new Vec3(8, 2, 12));
            if (player.position().subtract(middle).horizontalDistance() > 6.5 || player.getY() < middle.y - 1) player.teleportTo(middle.x, middle.y, middle.z);
        });
        var sequence = helper.startSequence().thenIdle(SPAWN);
        List<EntityType<? extends Mob>> types = List.of(EntityType.WARDEN, ModEntities.PRIMORDIAL.get(), ModEntities.FALLEN_ARCHANGEL.get(), ModEntities.ANCIENT_LICH.get(), ModEntities.FIRST_ARCANIST.get(), ModEntities.FIRST_ARCANIST.get());
        for (int i = 0; i < types.size(); i++) {
            EntityType<? extends Mob> type = types.get(i);
            boolean unbound = i == types.size() - 1;
            sequence.thenExecute(() -> {
                Mob mob = helper.spawn(type, 14, 2, 12);
                if (unbound) wound(mob, mob.getMaxHealth() + 100);
                now[0] = mob;
                name[0] = type.toShortString() + (unbound ? " unbound" : "");
            }).thenIdle(minute).thenExecute(() -> {
                check(now[0].isAlive(), name[0] + " is gone");
                name[0] = null;
                clean(helper);
            }).thenIdle(20);
        }
        sequence.thenExecute(() -> {
            pressure.forEach((who, sum) -> LogUtils.getLogger().info("PRESSURE {}: {} in a minute, {} at once {}", who, Math.round(sum), Math.round(greatest.get(who)), used.getOrDefault(who, Set.of())));
            double first = pressure.get("the_first_arcanist"), second = pressure.get("the_first_arcanist unbound");
            for (String who : List.of("the_primordial", "fallen_archangel", "ancient_lich")) check(first > pressure.get(who) * 2, "Not much harder than " + who + ": " + pressure);
            // Nobody hits who stands still as often as the Warden.
            check(first > pressure.get("warden") * 0.75 && second > pressure.get("warden") * 0.75, "Softer than the Warden: " + pressure);
            check(first + second > pressure.get("warden") * 1.8, "Not enough in all: " + pressure);
            check(used.get("the_first_arcanist").size() > 7 && used.get("the_first_arcanist unbound").size() > 7, "It only used " + used);
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            finish(helper, player);
        });
    }

    // ------------------------------------------------------------------ throne

    @GameTest(template = ARENA, batch = "arcanist_throne", timeoutTicks = 6000)
    public static void throneBringsItBack(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerLevel level = helper.getLevel();
        clean(helper);
        BlockPos throne = helper.absolutePos(new BlockPos(3, 4, 12));
        CitadelLayout zero = new CitadelLayout(BlockPos.ZERO, Rotation.NONE, 1), layout = new CitadelLayout(throne.subtract(zero.throne()), Rotation.NONE, 1);
        CitadelData data = CitadelData.get(level);
        ItemStack offering = new ItemStack(ModItems.ARCANIST_OFFERING.get(), 5);
        BlockState seat = CitadelBlocks.THRONE_OF_CONVERGENCE.get().defaultBlockState();
        Consumer<BlockPos> give = pos -> level.getBlockState(pos).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        java.util.function.Supplier<List<FirstArcanist>> masters = () -> level.getEntitiesOfClass(FirstArcanist.class, new AABB(throne).inflate(40), LivingEntity::isAlive);
        player.setItemInHand(InteractionHand.MAIN_HAND, offering);
        level.setBlockAndUpdate(throne, seat);
        level.setBlockAndUpdate(throne.above(3), seat);
        UUID[] before = {null};
        helper.onEachTick(() -> masters.get().forEach(FirstArcanist::pause));
        helper.startSequence().thenExecute(() -> {
            give.accept(throne);
            check(offering.getCount() == 5 && data.refusal(level, throne) == CitadelData.Refusal.NOT_LINKED, "An ornament took it");
            data.register(layout);
            data.register(layout);
        }).thenIdle(60).thenExecute(() -> {
            check(masters.get().size() == 1, "Masters: " + masters.get());
            before[0] = masters.get().get(0).getUUID();
            give.accept(throne);
            check(offering.getCount() == 5 && data.refusal(level, throne) == CitadelData.Refusal.BOSS_ALIVE, "It took it with the boss alive");
            // Broken and put back
            level.destroyBlock(throne, false);
            level.setBlockAndUpdate(throne, seat);
        }).thenIdle(60).thenExecute(() -> {
            check(masters.get().size() == 1, "Another one came with the throne: " + masters.get());
            check(!level.getEntitiesOfClass(ItemEntity.class, new AABB(throne).inflate(9), e -> e.getItem().is(ModItems.ARCANIST_OFFERING.get())).iterator().hasNext(), "An offering from nothing");
            wound(masters.get().get(0), 100000);
            check(data.refusal(level, throne) == CitadelData.Refusal.RESTING, "Not resting: " + data.refusal(level, throne));
            give.accept(throne);
            check(offering.getCount() == 5, "It took it too soon");
        }).thenIdle(CitadelData.REST_TICKS + 1).thenExecute(() -> {
            check(data.refusal(level, throne) == null && masters.get().isEmpty(), "Not ready: " + data.refusal(level, throne));
            give.accept(throne.above(3));
            check(offering.getCount() == 5, "The other throne took it");
            give.accept(throne);
            give.accept(throne);
            check(offering.getCount() == 4 && data.refusal(level, throne) == CitadelData.Refusal.RITUAL, "Offerings left: " + offering.getCount());
        }).thenIdle(100).thenExecute(() -> {
            check(masters.get().isEmpty(), "Too soon");
            check(CitadelData.load(data.save(new CompoundTag())).byThrone(throne).state() == CitadelData.State.RESUMMONING, "The ritual is not saved");
            level.destroyBlock(throne, false);
            int back = level.getEntitiesOfClass(ItemEntity.class, new AABB(throne).inflate(9), e -> e.getItem().is(ModItems.ARCANIST_OFFERING.get())).stream().mapToInt(e -> e.getItem().getCount()).sum();
            check(back == 1, "Offerings given back: " + back);
        }).thenIdle(220).thenExecute(() -> {
            check(masters.get().isEmpty(), "It came all the same");
            level.setBlockAndUpdate(throne, seat);
            give.accept(throne);
            check(offering.getCount() == 3, "The rebuilt throne does not work: " + data.refusal(level, throne));
        }).thenIdle(CitadelData.RITUAL_TICKS + 45).thenExecute(() -> {
            check(masters.get().size() == 1, "Masters after the ritual: " + masters.get());
            FirstArcanist boss = masters.get().get(0);
            check(!boss.getUUID().equals(before[0]) && !boss.isUnbound() && boss.getHealth() == boss.getMaxHealth() && boss.servants().isEmpty(), "Not a new one: " + boss.getHealth() + ", " + boss.isUnbound() + ", " + boss.servants() + ", hurt by " + boss.getLastDamageSource());
            check(CitadelData.load(data.save(new CompoundTag())).byThrone(throne).boss().equals(boss.getUUID()), "The boss is not saved");
            // Dead far from the arena, and with the throne missing
            boss.teleportTo(boss.getX() + 30, boss.getY(), boss.getZ());
            wound(boss, 100000);
            check(data.refusal(level, throne) == CitadelData.Refusal.RESTING, "Its death far away does not count");
            data.forget(layout.origin());
            clean(helper);
            finish(helper, player);
        });
    }
}
