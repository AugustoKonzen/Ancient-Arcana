package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.ScriptoriumBlock;
import com.ancientarcana.block.ScriptoriumBlockEntity;
import com.ancientarcana.block.ScriptoriumPart;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.enchantment.Decapitation;
import com.ancientarcana.entity.RaisedMinion;
import com.ancientarcana.magic.*;
import com.ancientarcana.registry.*;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.Spells;
import com.ancientarcana.worldgen.AncientMageTowerPiece;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** In-game checks of the rules in the design document. Run with {@code gradlew runGameTestServer}. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AncientArcanaTests {
    static final String ARENA = "gametest/arena";
    /** New players cannot be hurt during their first 60 ticks. */
    private static final int SPAWN_PROTECTION = 65;

    // ------------------------------------------------------------------ helpers

    static Spell spell(String name) {
        Spell spell = Spells.get(AncientArcana.id(name));
        if (spell == null) throw new IllegalStateException("Missing spell " + name);
        return spell;
    }

    static void check(boolean condition, String message) {
        if (!condition) throw new net.minecraft.gametest.framework.GameTestAssertException(message);
    }

    static void near(double actual, double expected, String what) {
        check(Math.abs(actual - expected) < 0.05, what + ": expected " + expected + " but was " + actual);
    }

    /** Survival player on a stone floor looking towards +X. */
    static ServerPlayer player(GameTestHelper helper) {
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) helper.setBlock(x, 1, z, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        // Creatures of the test world itself would wander into the line of fire.
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        AABB arena = new AABB(helper.absolutePos(BlockPos.ZERO), helper.absolutePos(new BlockPos(24, 12, 24)));
        level.getEntitiesOfClass(Mob.class, arena).forEach(Mob::discard);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "test-mage"));
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 pos = helper.absoluteVec(new Vec3(3.5, 2, 12.5));
        player.moveTo(pos.x, pos.y, pos.z, -90, 0);
        player.setYHeadRot(-90);
        level.addNewPlayer(player);
        PlayerMagic magic = MagicCapability.get(player);
        magic.setMana(AAConfig.BASE_MANA.get());
        return player;
    }

    /** Removes what the test world itself may have dropped in the arena (falling gravel) and any earlier hit. */
    private static void isolate(GameTestHelper helper, ServerPlayer player) {
        for (int x = 0; x < 12; x++) for (int y = 2; y < 6; y++) for (int z = 10; z < 15; z++) helper.setBlock(x, y, z, Blocks.AIR);
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
    }

    static PlayerMagic master(ServerPlayer player) {
        PlayerMagic magic = MagicCapability.get(player);
        magic.setProgression(900);
        magic.setMana(1000);
        Spells.all().forEach(magic::learn);
        magic.catalysts().addAll(List.of("skeleton", "zombie"));
        return magic;
    }

    private static Mob husk(GameTestHelper helper, int x) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(x, 2, 12));
        mob.setOnGround(true);
        return mob;
    }

    static boolean cast(ServerPlayer player, String name) {
        MagicCapability.get(player).select(spell(name));
        return SpellEngine.beginCast(player);
    }

    static void finish(GameTestHelper helper, ServerPlayer player) {
        player.discard();
        helper.succeed();
    }

    // ------------------------------------------------------------------ mana and learning

    @GameTest(template = ARENA)
    public static void costsAndCooldownsOfEverySpell(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Vec3 start = player.position();
        for (Spell spell : Spells.taught()) {
            // Fixed target so that every targeted spell has something to hit.
            Mob target = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(8, 2, 12));
            magic.setMana(1000);
            player.setPos(start);
            magic.select(spell);
            check(SpellEngine.beginCast(player), spell.id() + " could not be cast");
            double expected = spell.id().getPath().equals("raise_dead") ? 0 : 1000 - spell.manaCost();
            if (spell.isChanneled()) {
                check(magic.cooldown(spell) == 0, spell.id() + " started its cooldown before the channel ended");
                for (int i = 0; i < 10; i++) SpellEngine.tick(player); // two pulses of 5 ticks
                expected = 1000 - 2 * spell.manaCost() + 0; // regeneration is added below
                check(magic.mana() >= expected && magic.mana() < expected + 5, spell.id() + " channel cost is wrong: " + magic.mana());
                SpellEngine.endChannel(player);
            } else {
                near(magic.mana(), expected, spell.id() + " remaining mana");
            }
            int base = (int) (spell.cooldownSeconds() * 20);
            check(magic.cooldown(spell) >= base && magic.cooldown(spell) <= base + 40, spell.id() + " cooldown is wrong: " + magic.cooldown(spell));
            check(!SpellEngine.beginCast(player), spell.id() + " ignored its cooldown");
            magic.dash = null;
            target.discard();
        }
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void practiceAndNaturalCap(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = MagicCapability.get(player);
        near(magic.naturalMaxMana(), 100, "starting mana");
        magic.learn(spell("healing_light"));
        check(cast(player, "healing_light"), "Healing Light failed");
        near(magic.naturalMaxMana(), 100 + 40 * AAConfig.PRACTICE_RATE.get(), "practice gain");
        check(!cast(player, "fireball"), "Unknown spell was cast");
        magic.addProgression(5000);
        near(magic.naturalMaxMana(), 1000, "natural cap");

        // Max Mana goes beyond the cap but never counts as natural mana.
        ItemStack chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
        chest.enchant(ModEnchantments.MAX_MANA.get(), 5);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        near(MagicStats.maxMana(player, magic), 1125, "enchanted maximum");
        near(magic.naturalMaxMana(), 1000, "natural maximum with enchantment");
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void learningRequirements(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = MagicCapability.get(player);
        Spell gust = spell("wind_gust"), leap = spell("wind_leap");
        check(!SpellEngine.learn(player, gust), "Learned without items");
        gust.ingredients().forEach(i -> player.getInventory().add(i.copy()));
        check(SpellEngine.learn(player, gust), "Could not learn Wind Gust");
        check(player.getInventory().isEmpty(), "Ingredients were not consumed");
        near(magic.naturalMaxMana(), 105, "study bonus");
        check(!SpellEngine.learn(player, gust), "Learned twice");

        leap.ingredients().forEach(i -> player.getInventory().add(i.copy()));
        ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
        helmet.enchant(ModEnchantments.MAX_MANA.get(), 5);
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        magic.setProgression(190); // 290 natural + 125 from the enchantment
        check(!SpellEngine.learn(player, leap), "Enchantment mana unlocked a spell");
        magic.setProgression(200);
        check(SpellEngine.learn(player, leap), "Could not learn Wind Leap");
        near(magic.naturalMaxMana(), 310, "study bonus of a 300 mana spell");

        magic.setProgression(900);
        spell("flame_wave").ingredients().forEach(i -> player.getInventory().add(i.copy()));
        check(!SpellEngine.learn(player, spell("flame_wave")), "Prerequisite was ignored");
        int[] required = {100, 299, 300, 500, 700, 900}, bonus = {5, 5, 10, 15, 20, 25};
        for (Spell s : Spells.taught()) {
            for (int i = 0; i < required.length; i++) if (s.requiredMana() == required[i]) check(s.studyBonus() == bonus[i], "Bonus of " + s.id());
        }
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void creativeIsUnrestricted(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setGameMode(GameType.CREATIVE);
        PlayerMagic magic = MagicCapability.get(player);
        magic.setMana(0);
        check(cast(player, "earthquake") && cast(player, "earthquake"), "Creative casting was restricted");
        near(magic.naturalMaxMana(), 100, "creative casting is not practice");
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void leavingCreativeDropsUnknownSelection(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = MagicCapability.get(player);
        magic.learn(spell("fireball"));
        player.setGameMode(GameType.CREATIVE);
        magic.select(spell("earthquake"));
        SpellEngine.tick(player);
        check(magic.selected() == spell("earthquake"), "Creative lost its selection");
        player.setGameMode(GameType.SURVIVAL);
        SpellEngine.tick(player);
        check(magic.selected() == null, "Unknown spell stayed selected in survival");

        player.setGameMode(GameType.CREATIVE);
        magic.select(spell("fireball"));
        player.setGameMode(GameType.SURVIVAL);
        SpellEngine.tick(player);
        check(magic.selected() == spell("fireball"), "Learned spell was deselected");
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void stateSurvivesSaving(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        magic.setCooldown(spell("curse"), 77);
        magic.select(spell("curse"));
        PlayerMagic copy = new PlayerMagic();
        copy.load(magic.save());
        check(copy.save().equals(magic.save()), "Saved state differs");
        check(copy.cooldown(spell("curse")) == 77 && copy.learned().size() == Spells.all().size(), "State was lost");
        finish(helper, player);
    }

    // ------------------------------------------------------------------ equipment

    @GameTest(template = ARENA)
    public static void enchantmentsAndGlove(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        check(!ModEnchantments.ELEMENTAL_POWER.get().isCompatibleWith(ModEnchantments.powerFor(com.ancientarcana.spell.Element.FIRE).get()), "Power enchantments stack");
        check(ModEnchantments.ELEMENTAL_POWER.get().isCompatibleWith(ModEnchantments.MAX_MANA.get()), "Max Mana conflicts with power");

        ItemStack glove = new ItemStack(ModItems.ANCIENT_SPELL_GLOVE.get());
        check(ModEnchantments.ANCIENT_POWER.get().canEnchant(glove) && !ModEnchantments.ANCIENT_POWER.get().canEnchant(new ItemStack(Items.IRON_HELMET)), "Ancient Power category");
        glove.enchant(ModEnchantments.ANCIENT_POWER.get(), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, glove);
        ItemStack boots = new ItemStack(Items.IRON_BOOTS), legs = new ItemStack(Items.IRON_LEGGINGS), chest = new ItemStack(Items.IRON_CHESTPLATE);
        boots.enchant(ModEnchantments.powerFor(com.ancientarcana.spell.Element.FIRE).get(), 5);
        legs.enchant(ModEnchantments.ELEMENTAL_POWER.get(), 2);
        chest.enchant(ModEnchantments.COOLDOWN_REDUCTION.get(), 2);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        player.setItemSlot(EquipmentSlot.LEGS, legs);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        near(MagicStats.powerMultiplier(player, spell("fireball")), 2.2, "fire power");
        near(MagicStats.powerMultiplier(player, spell("frostbolt")), 1.2, "ice power");
        near(MagicStats.powerMultiplier(player, spell("curse")), 1, "darkness power");
        near(MagicStats.costMultiplier(player), 0.85, "Ancient Power");
        check(MagicStats.cooldownTicks(player, spell("fireball")) == 36, "Cooldown Reduction");
        check(cast(player, "fireball"), "Fireball failed with the glove");
        near(magic.mana(), 1000 - 25 * 0.85, "discounted cost");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        check(!cast(player, "frostbolt"), "Cast while holding another item");
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void decapitation(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var enchantment = ModEnchantments.DECAPITATION.get();
        check(enchantment.getMaxLevel() == 3, "Maximum level");
        for (var item : List.of(Items.IRON_SWORD, Items.IRON_AXE)) check(new ItemStack(item).canApplyAtEnchantingTable(enchantment), "Must fit " + item);
        for (var item : List.of(Items.IRON_PICKAXE, Items.IRON_HELMET, Items.BOW)) check(!enchantment.canEnchant(new ItemStack(item)), "Must not fit " + item);

        Mob skeleton = helper.spawnWithNoFreeWill(EntityType.SKELETON, new BlockPos(8, 2, 12));
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(8, 2, 14));
        var blow = player.damageSources().playerAttack(player);
        RandomSource random = RandomSource.create(42);
        for (int level = 0; level <= 3; level++) {
            ItemStack sword = new ItemStack(Items.IRON_SWORD);
            if (level > 0) sword.enchant(enchantment, level);
            player.setItemInHand(InteractionHand.MAIN_HAND, sword);
            int heads = 0, rolls = 10000;
            for (int i = 0; i < rolls; i++) if (Decapitation.roll(skeleton, blow, random).is(Items.SKELETON_SKULL)) heads++;
            check(Math.abs(heads / (double) rolls - level * 0.05) < 0.015, "Level " + level + " dropped " + heads + " of " + rolls);
        }
        for (int i = 0; i < 1000; i++) {
            check(Decapitation.roll(skeleton, player.damageSources().indirectMagic(player, player), random).isEmpty(), "A spell took a head");
            check(Decapitation.roll(cow, blow, random).isEmpty(), "Cows have no head item");
        }
        skeleton.discard();
        cow.discard();

        // Real kills: the odds of no head in 150 kills at 15% are one in tens of billions.
        BlockPos pos = helper.absolutePos(new BlockPos(8, 2, 12));
        for (int i = 0; i < 150; i++) helper.spawnWithNoFreeWill(EntityType.CREEPER, new BlockPos(8, 2, 12)).hurt(blow, 1000);
        int heads = dropped(helper, pos, Items.CREEPER_HEAD);
        check(heads > 0 && heads < 60, "Heads from 150 kills: " + heads);
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3)).forEach(ItemEntity::discard);
        finish(helper, player);
    }

    // ------------------------------------------------------------------ spells

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void fireballHurtsWithoutGriefing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        master(player);
        Mob target = husk(helper, 10);
        helper.setBlock(11, 2, 12, Blocks.GLASS);
        check(cast(player, "fireball"), "not cast");
        helper.runAfterDelay(30, () -> {
            check(target.getHealth() < target.getMaxHealth() && target.isOnFire(), "Fireball missed");
            helper.assertBlockPresent(Blocks.GLASS, 11, 2, 12);
            finish(helper, player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void frostboltStacksSlowness(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob target = husk(helper, 8);
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        target.setHealth(200);
        for (int i = 0; i < 6; i++) {
            helper.runAfterDelay(1 + i * 15, () -> {
                magic.setCooldown(spell("frostbolt"), 0);
                cast(player, "frostbolt");
            });
        }
        helper.runAfterDelay(25, () -> check(target.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == 1, "Second hit should give Slowness II"));
        helper.runAfterDelay(95, () -> {
            check(target.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == 3, "Slowness limit");
            finish(helper, player);
        });
    }

    @GameTest(template = ARENA)
    public static void frozenPrisonAndBosses(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob target = husk(helper, 8);
        check(cast(player, "frozen_prison"), "not cast");
        check(target.hasEffect(ModEffects.FROZEN.get()), "Target is not frozen");
        near(target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED), 0, "frozen speed");
        target.discard();
        Mob boss = helper.spawnWithNoFreeWill(EntityType.WARDEN, new BlockPos(8, 2, 12));
        magic.setCooldown(spell("frozen_prison"), 0);
        check(cast(player, "frozen_prison"), "not cast on boss");
        check(!boss.hasEffect(ModEffects.FROZEN.get()) && boss.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Boss rule");
        boss.discard();
        finish(helper, player);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void earthSpellsNeedGroundAndKeepTerrain(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        master(player);
        Mob grounded = husk(helper, 8);
        Mob flying = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 4, 14));
        flying.setNoGravity(true);
        flying.setOnGround(false);
        check(cast(player, "earthquake"), "not cast");
        check(grounded.getHealth() < grounded.getMaxHealth() && grounded.getDeltaMovement().y > 0.5, "Earthquake missed a grounded entity");
        near(flying.getHealth(), flying.getMaxHealth(), "health of the flying entity");
        flying.discard();
        grounded.discard();
        Mob spiked = husk(helper, 12);
        check(cast(player, "stone_spike"), "spikes not cast");
        helper.runAfterDelay(40, () -> {
            check(spiked.getHealth() < spiked.getMaxHealth(), "Stone Spike missed");
            for (int x = 4; x < 20; x++) {
                helper.assertBlockPresent(Blocks.STONE, x, 1, 12);
                helper.assertBlockNotPresent(Blocks.POINTED_DRIPSTONE, x, 2, 12);
            }
            finish(helper, player);
        });
    }

@GameTest(template = ARENA)
public static void lightningStrikeTransforms(GameTestHelper helper) {
    ServerPlayer player = player(helper);
    master(player);
    ServerLevel level = helper.getLevel();
    var before = new java.util.LinkedHashMap<EntityType<? extends Mob>, EntityType<? extends Mob>>();
    before.put(EntityType.PIG, EntityType.ZOMBIFIED_PIGLIN);
    before.put(EntityType.VILLAGER, EntityType.WITCH);
    before.put(EntityType.CREEPER, EntityType.CREEPER);
    before.put(EntityType.MOOSHROOM, EntityType.MOOSHROOM);
    before.forEach((from, to) -> {
        Mob mob = helper.spawnWithNoFreeWill(from, 7.5f, 2, 12.5f);
        mob.setOnGround(true);
        strike(player, mob);
        List<Mob> found = level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(1));
        check(found.size() == 1 && found.get(0).getType() == to && found.get(0).isAlive() && !found.get(0).isOnFire(), from + " became " + found);
        if (mob instanceof net.minecraft.world.entity.monster.Creeper creeper) {
            check(creeper.isPowered() && creeper.getHealth() == 15, "Creeper: charged " + creeper.isPowered() + ", health " + creeper.getHealth());
            creeper.invulnerableTime = 0;
            strike(player, mob);
            check(creeper.getHealth() <= 0, "A charged creeper is spared the damage");
        }
        if (mob instanceof net.minecraft.world.entity.animal.MushroomCow cow) check(cow.getVariant() == net.minecraft.world.entity.animal.MushroomCow.MushroomType.BROWN, "The mooshroom did not change");
        found.forEach(Mob::discard);
    });
    finish(helper, player);
}

private static void strike(ServerPlayer player, Mob target) {
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
    MagicCapability.get(player).setMana(1000);
    MagicCapability.get(player).setCooldown(spell("lightning_strike"), 0);
    check(cast(player, "lightning_strike"), "strike not cast");
}

@GameTest(template = ARENA)
public static void lightningSpells(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        master(player);
        Mob first = husk(helper, 8), second = husk(helper, 12), third = husk(helper, 16);
        for (Mob m : List.of(first, second, third)) {
            m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
            m.setHealth(100);
        }
        check(cast(player, "chain_lightning"), "chain not cast");
        float a = 100 - first.getHealth(), b = 100 - second.getHealth(), c = 100 - third.getHealth();
        check(a > b && b > c && c > 0, "Chain damage must fall: " + a + ", " + b + ", " + c);
        second.discard();
        third.discard();
        first.invulnerableTime = 0;
        float before = first.getHealth();
        check(cast(player, "lightning_strike"), "strike not cast");
        check(first.getHealth() < before, "Lightning Strike missed");
        finish(helper, player);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void windMagic(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob target = husk(helper, 6);
        check(cast(player, "wind_gust"), "gust not cast");
        for (int i = 0; i < 5; i++) SpellEngine.tick(player);
        check(target.getDeltaMovement().x > 0.3, "Wind Gust did not push");
        near(target.getHealth(), target.getMaxHealth(), "Wind Gust damage");
        SpellEngine.endChannel(player);
        helper.runAfterDelay(SPAWN_PROTECTION, () -> {
            isolate(helper, player);
            check(cast(player, "wind_leap"), "leap not cast");
            check(player.getDeltaMovement().x > 1, "No impulse");
            player.causeFallDamage(20, 1, player.damageSources().fall());
            near(player.getHealth(), 20, "health after the protected fall");
            check(magic.fallGuard == 0, "Protection must be used once");
            player.causeFallDamage(10, 1, player.damageSources().fall());
            check(player.getHealth() < 20, "Second fall must hurt");
            finish(helper, player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void lightMagic(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        player.setHealth(5);
        check(cast(player, "healing_light"), "healing not cast");
        near(player.getHealth(), 13, "healed health");
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 200));
        check(cast(player, "purification"), "purification not cast");
        check(!player.hasEffect(MobEffects.POISON) && player.hasEffect(MobEffects.DIG_SPEED), "Only harmful effects must go");
        Mob undead = husk(helper, 7);
        magic.setCooldown(spell("purification"), 0);
        check(cast(player, "purification") && undead.getHealth() < undead.getMaxHealth(), "Purification must hurt undead");
        undead.discard();

        helper.runAfterDelay(SPAWN_PROTECTION, () -> {
            isolate(helper, player);
            player.setHealth(20);
            magic.setMana(1000);
            check(cast(player, "divine_shield"), "shield not cast");
            player.hurt(player.damageSources().generic(), 15);
            near(player.getHealth(), 20, "health behind the shield");
            player.invulnerableTime = 0;
            player.hurt(player.damageSources().generic(), 8); // 5 absorbed, 3 pass
            near(player.getHealth(), 17, "health after the shield broke");
            check(!player.hasEffect(ModEffects.DIVINE_SHIELD.get()), "Broken shield must vanish");

            check(cast(player, "guardian_angel"), "angel not cast");
            player.invulnerableTime = 0;
            player.hurt(player.damageSources().generic(), 500);
            near(player.getHealth(), 2, "health after the rescue");
            check(player.hasEffect(MobEffects.REGENERATION) && player.hasEffect(MobEffects.DAMAGE_RESISTANCE), "Rescue effects");
            check(!player.hasEffect(ModEffects.GUARDIAN_ANGEL.get()), "Protection must be consumed");
            finish(helper, player);
        });
    }

    @GameTest(template = ARENA)
    public static void channelStopsWithoutMana(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob target = husk(helper, 7);
        player.setHealth(10);
        magic.setMana(25);
        check(cast(player, "life_drain"), "drain not cast");
        for (int i = 0; i < 30 && magic.channel != null; i++) SpellEngine.tick(player);
        check(magic.channel == null && magic.cooldown(spell("life_drain")) > 0, "Channel must end without mana");
        check(target.getHealth() < target.getMaxHealth() && player.getHealth() > 10, "Life was not transferred");
        magic.setMana(500);
        check(cast(player, "radiant_beam"), "beam not cast");
        float before = target.getHealth();
        for (int i = 0; i < 6; i++) SpellEngine.tick(player);
        check(target.getHealth() < before, "Beam did not hurt");
        SpellEngine.endChannel(player);
        finish(helper, player);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void curseAndSoulHarvest(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob target = husk(helper, 7);
        check(cast(player, "curse"), "curse not cast");
        target.hurt(target.damageSources().magic(), 8);
        near(target.getMaxHealth() - target.getHealth(), 10, "cursed damage");
        check(cast(player, "soul_harvest"), "harvest not cast");
        magic.setMana(100);
        target.invulnerableTime = 0;
        target.hurt(target.damageSources().magic(), 100);
        near(magic.mana(), 100 + spell("soul_harvest").param("mana_per_soul"), "mana from the soul");
        finish(helper, player);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void shadowStepRespectsWalls(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob crossed = husk(helper, 7);
        for (int y = 2; y < 7; y++) for (int z = 0; z < 24; z++) helper.setBlock(12, y, z, Blocks.STONE);
        helper.runAfterDelay(SPAWN_PROTECTION, () -> {
            isolate(helper, player);
            check(cast(player, "shadow_step"), "not cast");
            check(!player.hurt(player.damageSources().generic(), 5), "Shadow must be invulnerable");
            for (int i = 0; i < 20 && magic.dash != null; i++) SpellEngine.tick(player);
            double x = player.getX() - helper.absoluteVec(Vec3.ZERO).x;
            check(x > 11 && x < 12, "Must stop right before the wall, was at " + x);
            check(crossed.hasEffect(MobEffects.BLINDNESS), "Crossed entity must be blind");
            check(player.hurt(player.damageSources().generic(), 1), "Immunity must end");
            finish(helper, player);
        });
    }

    @GameTest(template = ARENA)
    public static void shadowStepKeepsTheCamera(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        // The client adds these packet rotations to its camera, so they must all be zero.
        List<ClientboundPlayerPositionPacket> moves = new ArrayList<>();
        player.connection = new ServerGamePacketListenerImpl(player.server, new Connection(PacketFlow.SERVERBOUND), player) {
            @Override
            public void send(Packet<?> packet) {
                if (packet instanceof ClientboundPlayerPositionPacket move) moves.add(move);
                super.send(packet);
            }
        };
        player.setYRot(-60);
        player.setXRot(-20);
        check(cast(player, "shadow_step"), "not cast");
        for (int i = 0; i < 20 && magic.dash != null; i++) SpellEngine.tick(player);
        check(magic.dash == null && !moves.isEmpty(), "The dash did not run");
        for (ClientboundPlayerPositionPacket move : moves) {
            near(move.getYRot(), 0, "camera yaw change");
            near(move.getXRot(), 0, "camera pitch change");
        }
        near(player.getYRot(), -60, "yaw");
        near(player.getXRot(), -20, "pitch");
        finish(helper, player);
    }    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void raiseDeadTable(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Spell raise = spell("raise_dead");
        magic.catalysts().clear();
        magic.setMana(500);
        check(!cast(player, "raise_dead") && magic.mana() == 500, "Needs a catalyst");
        magic.catalysts().add("skeleton");
        int[][] table = {{99, 0, 99}, {100, 1, 0}, {250, 2, 50}, {500, 5, 0}, {1000, 10, 0}, {780, 7, 80}};
        AABB area = player.getBoundingBox().inflate(12);
        for (int[] row : table) {
            magic.setCooldown(raise, 0);
            magic.setMana(row[0]);
            check(cast(player, "raise_dead") == row[1] > 0, "Casting with " + row[0]);
            near(magic.mana(), row[2], "mana left from " + row[0]);
        }
        helper.runAfterDelay(60, () -> {
            List<Mob> minions = helper.getLevel().getEntitiesOfClass(Mob.class, area, e -> e instanceof RaisedMinion m && player.getUUID().equals(m.getOwnerUUID()));
            check(minions.size() == 1 + 2 + 5 + 10 + 7, "Summoned " + minions.size());
            check(minions.stream().allMatch(m -> m.getType() == ModEntities.RAISED_SKELETON.get()), "Only skeletons were enabled");
            check(!minions.get(0).canAttack(player) && !Targeting.canHarm(player, minions.get(0)), "Minions must be allies");
            check(!minions.get(0).hurt(player.damageSources().mobAttack(minions.get(1)), 5), "Minions must not hurt each other");
            // The saved test world may still hold drops of natural mobs.
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
            minions.forEach(m -> m.hurt(m.damageSources().playerAttack(player), 1000));
        });
        helper.runAfterDelay(90, () -> {
            var items = helper.getLevel().getEntitiesOfClass(ItemEntity.class, area);
            check(items.isEmpty(), "Minions dropped items: " + items.stream().map(i -> i.getItem() + " at " + i.position().subtract(helper.absoluteVec(Vec3.ZERO))).toList());
            check(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, area).isEmpty(), "Minions dropped experience");
            finish(helper, player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "minions")
    public static void minionsFightForTheOwner(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        LivingEntity enemy = helper.spawn(EntityType.HUSK, new BlockPos(14, 2, 12));
        magic.setMana(300);
        check(cast(player, "raise_dead"), "not cast");
        helper.succeedWhen(() -> {
            check(!enemy.isAlive() || enemy.getHealth() < enemy.getMaxHealth(), "Minions are not attacking");
            player.discard();
        });
    }

    // ------------------------------------------------------------------ scriptorium, crafting and tower

    /** Uses the item on the floor at (5, 12); looking east, the table grows to the north. */
    private static void placeScriptorium(GameTestHelper helper, ServerPlayer player) {
        BlockPos floor = helper.absolutePos(new BlockPos(5, 1, 12));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ANCIENT_SCRIPTORIUM.get()));
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false));
    }

    private static int dropped(GameTestHelper helper, BlockPos pos, net.minecraft.world.item.Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3)).stream()
                .filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }

    @GameTest(template = ARENA)
    public static void scriptoriumNeedsRoomForBothHalves(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos clicked = new BlockPos(5, 2, 12), left = clicked.north(), right = clicked.south();
        helper.setBlock(left, Blocks.STONE);
        placeScriptorium(helper, player);
        helper.assertBlockProperty(clicked, ScriptoriumBlock.PART, ScriptoriumPart.SIDE);
        helper.assertBlockProperty(right, ScriptoriumBlock.PART, ScriptoriumPart.MAIN);
        helper.setBlock(right, Blocks.STONE);
        helper.assertBlockPresent(Blocks.AIR, clicked);
        placeScriptorium(helper, player);
        helper.assertBlockPresent(Blocks.AIR, clicked);
        check(player.getMainHandItem().getCount() == 1, "Item was used without room");
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void scriptoriumBreaksAsOne(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(5, 2, 12));
        for (GameType mode : new GameType[]{GameType.SURVIVAL, GameType.CREATIVE}) for (BlockPos broken : new BlockPos[]{pos, pos.north()}) {
            player.setGameMode(mode);
            placeScriptorium(helper, player);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ANCIENT_GRIMOIRE.get()));
            player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            helper.assertBlockProperty(new BlockPos(5, 2, 11), ScriptoriumBlock.HAS_GRIMOIRE, true);
            player.gameMode.destroyBlock(broken);
            String when = " in " + mode + " at " + broken;
            check(helper.getLevel().getBlockState(pos).isAir() && helper.getLevel().getBlockState(pos.north()).isAir(), "A half was left" + when);
            int tables = dropped(helper, pos, ModItems.ANCIENT_SCRIPTORIUM.get()), books = dropped(helper, pos, ModItems.ANCIENT_GRIMOIRE.get());
            check(tables == (mode == GameType.SURVIVAL ? 1 : 0) && books == 1, "Dropped " + tables + " tables and " + books + " books" + when);
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3)).forEach(ItemEntity::discard);
        }
        finish(helper, player);
    }

    /** Walks two laps around the table: the book must keep facing the reader without ever spinning the long way. */
    @GameTest(template = ARENA)
    public static void grimoireFollowsTheReader(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        placeScriptorium(helper, player);
        BlockPos pos = helper.absolutePos(new BlockPos(5, 2, 12));
        var state = helper.getLevel().getBlockState(pos);
        var table = (ScriptoriumBlockEntity) helper.getLevel().getBlockEntity(pos);
        Vec3 center = ScriptoriumBlock.center(state, pos);
        for (int step = 0; step <= 160; step++) {
            double angle = step * Math.PI / 40;
            Vec3 reader = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            player.setPos(center.x + reader.x * 2.5, pos.getY(), center.z + reader.z * 2.5);
            ScriptoriumBlockEntity.animate(helper.getLevel(), pos, state, table);
            check(Math.abs(table.bookYaw(1) - table.bookYaw(0)) < 0.2, "Book jumped at step " + step);
            Vec3 front = new Vec3(0, 0, -1).yRot(table.bookYaw(1));
            check(front.dot(reader) > 0.9, "Book looks away at step " + step + ": " + front + " vs " + reader);
        }
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void scriptoriumStoresTheGrimoire(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(5, 2, 12));
        placeScriptorium(helper, player);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ANCIENT_GRIMOIRE.get()));
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        check(player.getMainHandItem().isEmpty(), "Book was not inserted");
        helper.assertBlockProperty(new BlockPos(5, 2, 12), ScriptoriumBlock.HAS_GRIMOIRE, true);
        helper.assertBlockProperty(new BlockPos(5, 2, 11), ScriptoriumBlock.HAS_GRIMOIRE, true);
        hit = new BlockHitResult(Vec3.atCenterOf(pos.north()), Direction.UP, pos.north(), false); // the other half works too

        // Sneaking returns the book even with another item in hand.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT));
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        check(player.getInventory().contains(new ItemStack(ModItems.ANCIENT_GRIMOIRE.get())), "Book was not returned");
        helper.assertBlockProperty(new BlockPos(5, 2, 12), ScriptoriumBlock.HAS_GRIMOIRE, false);
        helper.assertBlockProperty(new BlockPos(5, 2, 11), ScriptoriumBlock.HAS_GRIMOIRE, false);
        check(helper.getLevel().getBlockEntity(pos) instanceof ScriptoriumBlockEntity table && !table.hasGrimoire(), "Table still holds the book");
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void craftingKeepsTheGrimoire(GameTestHelper helper) {
        var menu = new AbstractContainerMenu(null, -1) {
            @Override public ItemStack quickMoveStack(Player p, int slot) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(Player p) { return true; }
        };
        var grid = new TransientCraftingContainer(menu, 3, 3);
        for (int i = 0; i < 3; i++) grid.setItem(i, new ItemStack(Items.SPRUCE_PLANKS));
        for (int i : new int[]{3, 5, 6, 8}) grid.setItem(i, new ItemStack(Items.BIRCH_LOG));
        grid.setItem(4, new ItemStack(ModItems.ANCIENT_GRIMOIRE.get()));
        var recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel()).orElseThrow();
        check(recipe.assemble(grid, helper.getLevel().registryAccess()).is(ModItems.ANCIENT_SCRIPTORIUM.get()), "Wrong result");
        var left = recipe.getRemainingItems(grid);
        for (int i = 0; i < left.size(); i++) check(left.get(i).is(ModItems.ANCIENT_GRIMOIRE.get()) == (i == 4), "Remaining item in slot " + i);
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void towerCanAlwaysBeClimbed(GameTestHelper helper) {
        for (long seed = 0; seed < 5000; seed++) {
            var steps = AncientMageTowerPiece.staircase(seed).stream().filter(s -> !s.missing()).toList();
            check(steps.get(0).y() == 1 && steps.get(steps.size() - 1).y() == AncientMageTowerPiece.TOP, "Staircase must link the floors");
            for (int i = 1; i < steps.size(); i++) {
                var a = steps.get(i - 1);
                var b = steps.get(i);
                int gap = Math.max(Math.abs(a.x() - b.x()), Math.abs(a.z() - b.z()));
                check(gap <= 2 && b.y() - a.y() <= 1, "Impossible jump with seed " + seed);
            }
        }
        helper.succeed();
    }

    /** Builds real towers and checks headroom, chest and loot. */
    @GameTest(template = ARENA)
    public static void towerIsBuiltCorrectly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (long seed = 1; seed <= 6; seed++) {
            BlockPos base = helper.absolutePos(new BlockPos(12, 0, 12)).offset(0, 120, 0);
            var piece = new AncientMageTowerPiece(base, seed);
            piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(seed),
                    BoundingBox.fromCorners(base.offset(-20, -200, -20), base.offset(20, 60, 20)), new ChunkPos(base), base);
            for (var s : AncientMageTowerPiece.staircase(seed)) {
                BlockPos p = base.offset(s.x(), s.y(), s.z());
                check(level.getBlockState(p).isAir() == s.missing(), "Step mismatch at " + s);
                for (int up = 1; up <= 3; up++) check(level.getBlockState(p.above(up)).getCollisionShape(level, p.above(up)).isEmpty(), "No headroom over " + s + " seed " + seed);
            }
            check(level.getBlockEntity(base.above(AncientMageTowerPiece.TOP + 1)) instanceof ChestBlockEntity, "Chest is missing");
            check(!level.getBlockState(base.above(AncientMageTowerPiece.TOP)).isAir(), "Chest has no floor");
            for (BlockPos p : BlockPos.betweenClosed(base.offset(-7, -20, -7), base.offset(7, 40, 7))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        }
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void towerLoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var table = level.getServer().getLootData().getLootTable(AncientMageTowerPiece.LOOT);
        RandomSource seeds = RandomSource.create(42); // consecutive seeds would give correlated rolls
        int rolls = 4000, gloves = 0, leather = 0, diamonds = 0, saplings = 0, gold = 0;
        for (int i = 0; i < rolls; i++) {
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.ZERO)
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
            int books = 0, iron = 0, bones = 0;
            for (ItemStack s : table.getRandomItems(params, seeds.nextLong())) {
                if (s.is(ModItems.ANCIENT_GRIMOIRE.get())) books += s.getCount();
                if (s.is(Items.IRON_INGOT)) iron += s.getCount();
                if (s.is(Items.BONE)) bones += s.getCount();
                if (s.is(ModItems.ANCIENT_SPELL_GLOVE.get())) gloves++;
                if (s.is(Items.LEATHER)) leather++;
                if (s.is(Items.DIAMOND)) diamonds++;
                if (s.is(Items.GOLD_INGOT)) gold++;
                if (s.is(net.minecraft.tags.ItemTags.SAPLINGS)) saplings++;
            }
            check(books == 1 && iron >= 3 && iron <= 10 && bones >= 5 && bones <= 8, "Guaranteed loot: " + books + "/" + iron + "/" + bones);
        }
        double[] found = {gloves, leather, diamonds, gold, saplings}, chance = {0.30, 0.70, 0.35, 0.60, 0.85};
        for (int i = 0; i < found.length; i++) check(Math.abs(found[i] / rolls - chance[i]) < 0.04, "Loot chance " + i + " was " + found[i] / rolls);
        helper.succeed();
    }
}
