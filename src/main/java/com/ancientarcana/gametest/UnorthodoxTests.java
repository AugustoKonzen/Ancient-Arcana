package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.entity.FishProjectile;
import com.ancientarcana.entity.PanicCreeper;
import com.ancientarcana.item.AncientThomeItem;
import com.ancientarcana.magic.Displacement;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.Spells;
import com.ancientarcana.spell.unorthodox.Inconvenience;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.ancientarcana.gametest.AncientArcanaTests.*;

/** Checks of the secret spells against their design document. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UnorthodoxTests {
    private static final String ARENA = AncientArcanaTests.ARENA;

    /** A husk in front of the player, with physics but nothing it wants to do. */
    private static Mob target(GameTestHelper helper, int x) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(x, 2, 12));
        mob.setOnGround(true);
        return mob;
    }

    private static <T extends Entity> List<T> nearby(GameTestHelper helper, Class<T> type) {
        return helper.getLevel().getEntitiesOfClass(type, new AABB(helper.absolutePos(new BlockPos(-2, -2, -2)), helper.absolutePos(new BlockPos(26, 40, 26))));
    }

    private static void same(Vec3 actual, Vec3 expected, String what) {
        check(actual.distanceTo(expected) < 0.01, what + ": expected " + expected + " but was " + actual);
    }

    // ------------------------------------------------------------------ learning and secrecy

    @GameTest(template = ARENA)
    public static void thomeIsTheOnlyTeacher(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = MagicCapability.get(player);
        List<Spell> secret = Spells.ofSchool(School.UNORTHODOX);
        check(secret.size() == 9, "There should be 9 unorthodox spells");
        magic.setProgression(900);
        for (Spell spell : secret) check(!SpellEngine.learn(player, spell), "The scriptorium taught " + spell.id());
        player.setGameMode(GameType.CREATIVE);
        for (Spell spell : secret) check(!SpellEngine.learn(player, spell), "The creative scriptorium taught " + spell.id());
        check(SpellEngine.available(player).equals(List.copyOf(Spells.all())), "Something is missing in the creative menu");
        player.setGameMode(GameType.SURVIVAL);
        check(SpellEngine.available(player).isEmpty(), "Creative left spells behind");

        magic.setProgression(0);
        for (Spell spell : secret) {
            player.setItemInHand(InteractionHand.MAIN_HAND, AncientThomeItem.of(spell));
            player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            check(magic.knows(spell) && player.getMainHandItem().isEmpty(), "Thome did not teach " + spell.id());
            player.setItemInHand(InteractionHand.MAIN_HAND, AncientThomeItem.of(spell));
            player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            check(!player.getMainHandItem().isEmpty(), "Known spell wasted a thome");
        }
        check(magic.selected() == secret.get(0) && SpellEngine.available(player).equals(secret), "Learned spells are not available");
        near(magic.naturalMaxMana(), 100, "thomes are not study");
        var access = helper.getLevel().registryAccess();
        check(helper.getLevel().getRecipeManager().getRecipes().stream().noneMatch(r -> r.getResultItem(access).is(ModItems.ANCIENT_UNORTHODOX_THOME.get())), "A thome can be crafted");
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void commandsTeach(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var commands = helper.getLevel().getServer().getCommands();
        var source = player.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        var expected = java.util.Map.of("learncommon", Spells.taught(), "learnunorthodox", Spells.ofSchool(School.UNORTHODOX), "learnall", List.copyOf(Spells.all()));
        expected.forEach((command, spells) -> {
            commands.performPrefixedCommand(source, "ancientarcana reset");
            check(SpellEngine.available(player).isEmpty(), "reset left spells");
            commands.performPrefixedCommand(source, "ancientarcana " + command);
            check(SpellEngine.available(player).equals(spells), command + " taught something else");
        });
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void costsAndCooldowns(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        String[] names = {"chickenmancy", "minor_inconvenience", "yeet", "exchange", "summon_anvil", "random_teleport", "levitate", "fish", "greater_yeet"};
        double[] costs = {150, 75, 100, 125, 50, 80, 5, 25, 1000}, cooldowns = {20, 8, 5, 12, 6, 10, 5, 2, 300};
        for (int i = 0; i < names.length; i++) {
            Spell spell = spell(names[i]);
            near(spell.manaCost(), costs[i], names[i] + " cost");
            near(spell.cooldownSeconds(), cooldowns[i], names[i] + " cooldown");
        }
        Vec3 start = player.position();
        for (Spell spell : Spells.ofSchool(School.UNORTHODOX)) {
            player.moveTo(start.x, start.y, start.z, -90, 0);
            Mob target = target(helper, 8);
            magic.setMana(1000);
            check(cast(player, spell.id().getPath()), spell.id() + " could not be cast");
            if (spell.isChanneled()) {
                for (int i = 0; i < 10; i++) SpellEngine.tick(player); // two pulses
                check(magic.mana() >= 990 && magic.mana() < 995, "Channel cost is wrong: " + magic.mana());
                SpellEngine.endChannel(player);
            } else {
                near(magic.mana(), 1000 - spell.manaCost(), spell.id() + " remaining mana");
            }
            check(magic.cooldown(spell) == (int) (spell.cooldownSeconds() * 20), spell.id() + " cooldown is wrong");
            target.discard();
        }
        // Without a target nothing is spent.
        player.moveTo(start.x, start.y, start.z, -90, -90);
        for (Spell spell : Spells.ofSchool(School.UNORTHODOX)) {
            if (spell == spell("fish")) continue;
            magic.setCooldown(spell, 0);
            magic.setMana(1000);
            check(!cast(player, spell.id().getPath()), spell.id() + " needs a target");
            near(magic.mana(), 1000, "mana of a failed cast");
        }
        nearby(helper, Entity.class).forEach(e -> { if (!(e instanceof ServerPlayer)) e.discard(); });
        finish(helper, player);
    }

    // ------------------------------------------------------------------ spells

    @GameTest(template = ARENA)
    public static void chickenOnlyLooks(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        master(player);
        Mob husk = target(helper, 8);
        float health = husk.getHealth();
        check(cast(player, "chickenmancy") && husk.hasEffect(ModEffects.CHICKEN.get()), "No disguise");
        check(husk.isAlive() && husk.getType() == EntityType.HUSK && husk.getHealth() == health, "Chickenmancy changed more than the looks");
        check(husk.getEffect(ModEffects.CHICKEN.get()).getDuration() == 400, "Wrong duration");
        husk.discard();
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void yeetFollowsTheLook(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        master(player);
        double[] speeds = new double[2];
        for (int i = 0; i < 2; i++) {
            Mob husk = target(helper, 8);
            MagicCapability.get(player).setMana(1000);
            check(cast(player, i == 0 ? "yeet" : "greater_yeet"), "Could not cast");
            Vec3 v = husk.getDeltaMovement();
            check(v.x > 3 && Math.abs(v.z) < 0.01 && v.y > 0, "Wrong direction " + v);
            check(husk.getHealth() == husk.getMaxHealth(), "Yeet hurt directly");
            speeds[i] = v.length();
            husk.discard();
        }
        check(speeds[1] > speeds[0] * 8, "Greater Yeet is not absurd");
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void exchangeSwapsEverythingButRotation(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        master(player);
        Mob husk = target(helper, 9);
        husk.setYRot(37);
        husk.setDeltaMovement(0.1, 0, 0.2);
        Vec3 mine = player.position(), its = husk.position();
        check(cast(player, "exchange"), "Could not cast");
        same(player.position(), its, "caster");
        same(husk.position(), mine, "target");
        check(Mth.degreesDifferenceAbs(player.getYRot(), -90) < 0.01 && Mth.degreesDifferenceAbs(husk.getYRot(), 37) < 0.01, "Rotation changed");
        same(husk.getDeltaMovement(), new Vec3(0.1, 0, 0.2), "movement");
        husk.discard();
        finish(helper, player);
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void anvilFalls(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        master(player);
        Mob husk = target(helper, 8);
        check(cast(player, "summon_anvil"), "Could not cast");
        var anvils = nearby(helper, FallingBlockEntity.class);
        check(anvils.size() == 1 && anvils.get(0).getBlockState().is(Blocks.ANVIL) && anvils.get(0).getY() > husk.getY() + 6, "No anvil above the target");
        helper.runAfterDelay(40, () -> {
            check(!husk.isAlive() || husk.getHealth() < husk.getMaxHealth(), "The anvil did not hurt");
            nearby(helper, FallingBlockEntity.class).forEach(Entity::discard);
            for (int y = 2; y < 6; y++) helper.setBlock(8, y, 12, Blocks.AIR);
            husk.discard();
            finish(helper, player);
        });
    }

    @GameTest(template = ARENA)
    public static void randomTeleportFindsRoom(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        master(player);
        for (int i = 0; i < 20; i++) {
            Mob husk = target(helper, 8);
            Vec3 before = husk.position();
            check(cast(player, "random_teleport"), "Could not cast");
            check(husk.position().distanceTo(before) > 5, "Did not move");
            check(Displacement.fits(husk, husk.position()) && !Displacement.fits(husk, husk.position().add(0, -0.5, 0)), "Bad place " + husk.position());
            MagicCapability.get(player).setCooldown(spell("random_teleport"), 0);
            MagicCapability.get(player).setMana(1000);
            husk.discard();
        }
        finish(helper, player);
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void levitateLiftsWhileHeld(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob husk = target(helper, 8);
        double floor = husk.getY();
        check(cast(player, "levitate"), "Could not cast");
        helper.onEachTick(() -> { if (magic.channel != null) SpellEngine.tick(player); });
        helper.runAfterDelay(15, () -> {
            check(husk.getY() > floor + 2, "Only rose " + (husk.getY() - floor));
            check(husk.getHealth() == husk.getMaxHealth(), "Levitate hurt");
            husk.teleportTo(husk.getX() + 60, husk.getY(), husk.getZ());
            SpellEngine.tick(player);
            check(magic.channel == null && magic.cooldown(spell("levitate")) > 0, "Channel survived losing its target");
            husk.discard();
            finish(helper, player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 60)
    public static void fishKnocksBack(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        master(player);
        Mob husk = target(helper, 7);
        double x = husk.getX();
        check(cast(player, "fish") && nearby(helper, FishProjectile.class).size() == 1, "No fish");
        helper.runAfterDelay(20, () -> {
            check(husk.getX() > x + 6, "Knockback was only " + (husk.getX() - x));
            check(husk.getHealth() > husk.getMaxHealth() - 1.5, "The fish hurt too much: " + husk.getHealth());
            husk.discard();
            finish(helper, player);
        });
    }

    // ------------------------------------------------------------------ minor inconvenience

    @GameTest(template = ARENA)
    public static void backlashChoosesTheVictim(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Vec3 start = player.position();
        var chance = AAConfig.spell(spell("minor_inconvenience")).params().get("backlash_chance");
        double normal = chance.get();
        check(normal > 0 && normal < 1, "Backlash must be a chance");
        try {
            for (double value : new double[]{0, 1}) {
                chance.set(value);
                for (int i = 0; i < 40; i++) {
                    player.moveTo(start.x, start.y, start.z, -90, 0);
                    player.setDeltaMovement(Vec3.ZERO);
                    Mob husk = target(helper, 8);
                    husk.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
                    husk.setDeltaMovement(Vec3.ZERO);
                    LivingEntity spared = value == 0 ? player : husk;
                    Vec3 place = spared.position();
                    float yaw = spared.getYRot();
                    magic.setMana(1000);
                    magic.setCooldown(spell("minor_inconvenience"), 0);
                    check(cast(player, "minor_inconvenience"), "Nothing happened");
                    same(spared.position(), place, "position of the spared one");
                    same(spared.getDeltaMovement(), Vec3.ZERO, "movement of the spared one");
                    check(spared.getYRot() == yaw && spared.getActiveEffects().isEmpty(), "The spared one was affected");
                    check(!husk.getMainHandItem().isEmpty() || value == 0, "The spared one dropped an item");
                    husk.discard();
                }
            }
        } finally {
            chance.set(normal);
        }
        nearby(helper, Entity.class).forEach(e -> { if (!(e instanceof ServerPlayer)) e.discard(); });
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void inventoryInconveniences(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var inventory = player.getInventory();
        check(!Inconvenience.BUTTERFINGERS.apply(player, player) && !Inconvenience.INVENTORY_MANAGEMENT.apply(player, player), "Empty pockets were accepted");
        var kinds = List.of(Items.STICK, Items.APPLE, Items.BONE, Items.STONE);
        for (int i = 0; i < kinds.size(); i++) inventory.setItem(i * 2, new ItemStack(kinds.get(i), i + 3));
        inventory.setItem(20, new ItemStack(Items.DIAMOND, 7));
        List<ItemStack> before = new ArrayList<>(inventory.items);
        check(Inconvenience.INVENTORY_MANAGEMENT.apply(player, player), "Did not shuffle");
        for (int i = 0; i < kinds.size(); i++) check(inventory.countItem(kinds.get(i)) == i + 3, "Shuffling changed the items");
        check(inventory.items.subList(9, 36).equals(before.subList(9, 36)), "Shuffling left the hotbar");
        check(!inventory.items.subList(0, 9).equals(before.subList(0, 9)), "Same order");

        for (int left = 5; left > 0; left--) {
            check(Inconvenience.BUTTERFINGERS.apply(player, player), "Did not drop");
            check(inventory.items.stream().filter(s -> !s.isEmpty()).count() == left - 1, "Dropped the wrong amount");
        }
        check(nearby(helper, ItemEntity.class).stream().mapToInt(e -> e.getItem().getCount()).sum() == 3 + 4 + 5 + 6 + 7, "Items were lost");
        nearby(helper, ItemEntity.class).forEach(Entity::discard);
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void wrongWayAndFlashbang(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob husk = target(helper, 8);
        for (LivingEntity victim : new LivingEntity[]{player, husk}) {
            Vec3 look = victim.getLookAngle(), place = victim.position();
            check(Inconvenience.WRONG_WAY.apply(player, victim), "Did not turn");
            same(victim.getLookAngle().multiply(1, 0, 1), look.multiply(-1, 0, -1), "look");
            same(victim.position(), place, "position");
            check(Inconvenience.FLASHBANG.apply(player, victim) && victim.getHealth() == victim.getMaxHealth(), "Flashbang hurt");
        }
        check(husk.hasEffect(MobEffects.BLINDNESS), "Mobs should be blinded");
        check(Inconvenience.UPSIDE_DOWN.apply(player, player) && !Inconvenience.UPSIDE_DOWN.apply(player, husk), "Only players have a camera");
        husk.discard();
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void buriedAlive(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (int x = 12; x < 19; x++) for (int z = 9; z < 16; z++) for (int y = 1; y < 11; y++) helper.setBlock(x, y, z, Blocks.STONE);
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(15, 11, 12));
        double surface = husk.getY();
        check(Inconvenience.BURIED.apply(player, husk), "Was not buried");
        check(husk.getY() <= surface - 5, "Too shallow");
        check(Displacement.fits(husk, husk.position()) && !husk.isInWall(), "Suffocating");
        for (int y = 8; y < 11; y++) helper.assertBlockPresent(Blocks.STONE, new BlockPos(15, y, 12));
        for (int x = 12; x < 19; x++) for (int z = 9; z < 16; z++) for (int y = 2; y < 11; y++) helper.setBlock(x, y, z, Blocks.AIR);
        husk.discard();
        nearby(helper, ItemEntity.class).forEach(Entity::discard);
        finish(helper, player);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void minorElevationIsNotMinor(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob husk = target(helper, 8);
        husk.setPos(husk.getX(), 250, husk.getZ()); // the arena is under natural ground
        double floor = husk.getY();
        double[] top = {0};
        check(Inconvenience.MINOR_ELEVATION.apply(player, husk), "Did not launch");
        helper.onEachTick(() -> top[0] = Math.max(top[0], husk.getY() - floor));
        helper.runAfterDelay(125, () -> {
            check(top[0] > 900 && top[0] < 1100, "Rose " + top[0]);
            husk.discard();
            finish(helper, player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void cardiacTestIsHarmless(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        nearby(helper, ItemEntity.class).forEach(Entity::discard); // from earlier runs of the test world
        Mob husk = target(helper, 12);
        ItemEntity item = helper.spawnItem(Items.DIAMOND, 12.5f, 2, 14.5f);
        check(Inconvenience.CARDIAC_TEST.apply(player, husk), "Nothing appeared");
        var creepers = nearby(helper, PanicCreeper.class);
        check(creepers.size() == 10, "There should be 10 creepers");
        creepers.forEach(c -> check(c.distanceTo(husk) < 4 && c.getSwellDir() > 0, "Not surrounding, or not swelling"));
        creepers.get(0).hurt(helper.getLevel().damageSources().playerAttack(player), 100);
        helper.runAfterDelay(20, () -> check(nearby(helper, PanicCreeper.class).size() == 10, "They left too early"));
        helper.runAfterDelay(35, () -> {
            check(nearby(helper, PanicCreeper.class).isEmpty(), "Creepers stayed");
            check(husk.getHealth() == husk.getMaxHealth() && item.isAlive(), "Something was hurt");
            for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) helper.assertBlockPresent(Blocks.STONE, new BlockPos(x, 1, z));
            check(nearby(helper, ItemEntity.class).size() == 1 && nearby(helper, ExperienceOrb.class).isEmpty(), "Creepers dropped something");
            item.discard();
            husk.discard();
            finish(helper, player);
        });
    }
}
