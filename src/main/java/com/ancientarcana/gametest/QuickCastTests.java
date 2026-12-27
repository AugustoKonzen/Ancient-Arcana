package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.item.weapon.WeaponAbilities;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SupremeCasting;
import com.ancientarcana.network.CastPacket;
import com.ancientarcana.network.QuickSlotPacket;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.Spells;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.List;

import static com.ancientarcana.gametest.AncientArcanaTests.*;

/** The three slots, and that a spell asked for with a key of its own is cast exactly like the selected one. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class QuickCastTests {
    private static final String ARENA = "gametest/arena";

    private QuickCastTests() {}

    private static boolean assign(ServerPlayer player, int slot, String name) { return SpellEngine.assignQuick(player, slot, AncientArcana.id(name)); }

    private static void slots(PlayerMagic magic, String when, String... names) {
        for (int i = 0; i < 3; i++) check(magic.quick(i) == (names[i] == null ? null : spell(names[i])), "Slot " + i + " " + when + ": " + magic.quick(i));
    }

    private static void rest(PlayerMagic magic) {
        magic.setMana(1000);
        magic.dash = null;
        Spells.all().forEach(s -> magic.setCooldown(s, 0));
    }

    @GameTest(template = ARENA)
    public static void quickSlotsBelongToTheCharacter(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = MagicCapability.get(player);
        for (String known : List.of("wind_leap", "shadow_step", "divine_shield", "levitate")) magic.learn(spell(known));
        slots(magic, "at first", null, null, null);
        check(assign(player, 0, "wind_leap") && assign(player, 1, "shadow_step") && assign(player, 2, "levitate"), "Known spells were refused");
        for (int wrong : new int[]{-1, 3, 100}) check(!assign(player, wrong, "wind_leap"), "There is a slot " + wrong);
        check(!assign(player, 0, "earthquake") && !assign(player, 0, "nothing_like_that"), "A spell that is not known was accepted");
        check(!magic.knows(spell("earthquake")), "Asking for a spell teaches it");
        slots(magic, "after the wrong requests", "wind_leap", "shadow_step", "levitate");
        assign(player, 2, "wind_leap");
        slots(magic, "after moving", null, "shadow_step", "wind_leap");
        check(SpellEngine.assignQuick(player, 1, null), "Not emptied");
        assign(player, 0, "divine_shield");
        slots(magic, "after emptying", "divine_shield", null, "wind_leap");

        // Saved by name; characters from before have none, and spells that no longer exist are forgotten.
        CompoundTag saved = magic.save();
        PlayerMagic copy = new PlayerMagic();
        copy.load(saved);
        slots(copy, "after loading", "divine_shield", null, "wind_leap");
        CompoundTag old = saved.copy();
        old.remove("QuickCast");
        copy.load(old);
        slots(copy, "of an old character", null, null, null);
        check(copy.knows(spell("wind_leap")), "The old character forgot");
        old = saved.copy();
        old.getList("QuickCast", Tag.TAG_STRING).set(0, net.minecraft.nbt.StringTag.valueOf("ancientarcana:removed_spell"));
        magic.load(old);
        SpellEngine.tick(player);
        check(magic.save().getList("QuickCast", Tag.TAG_STRING).getString(0).isEmpty(), "A spell that does not exist keeps its slot");
        slots(magic, "without the one that is gone", null, null, "wind_leap");

        // Another body, by death or by the End.
        magic.setCooldown(spell("wind_leap"), 50);
        for (boolean death : new boolean[]{true, false}) {
            ServerPlayer next = new ServerPlayer(player.server, player.serverLevel(), player.getGameProfile());
            MinecraftForge.EVENT_BUS.post(new PlayerEvent.Clone(next, player, death));
            slots(MagicCapability.get(next), "in the next body", null, null, "wind_leap");
            check(MagicCapability.get(next).cooldown(spell("wind_leap")) == 50, "Cooldown lost with the body");
            player.reviveCaps();
        }
        magic = MagicCapability.get(player);

        // Creative lends every spell, for as long as it lasts.
        player.setGameMode(GameType.CREATIVE);
        check(assign(player, 0, "earthquake"), "Creative refused a spell");
        SpellEngine.tick(player);
        slots(magic, "in Creative", "earthquake", null, "wind_leap");
        player.setGameMode(GameType.SURVIVAL);
        SpellEngine.tick(player);
        slots(magic, "back in Survival", null, null, "wind_leap");
        check(!SpellEngine.beginCast(player, 0, 1), "The empty slot casts");
        magic.forgetAll();
        slots(magic, "after a reset", null, null, null);

        // What travels through the network
        for (QuickSlotPacket packet : List.of(new QuickSlotPacket(2, AncientArcana.id("curse")), new QuickSlotPacket(0, null))) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            packet.write(buf);
            check(new QuickSlotPacket(buf).equals(packet) && !buf.isReadable(), "Changed on the way: " + packet);
        }
        for (CastPacket packet : List.of(new CastPacket(SpellEngine.MAIN, 1, true), new CastPacket(2, 70000, false))) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            packet.write(buf);
            check(new CastPacket(buf).equals(packet) && !buf.isReadable(), "Changed on the way: " + packet);
        }
        finish(helper, player);
    }

    /** Every spell, with both inputs and with and without the glove. */
    @GameTest(template = ARENA)
    public static void quickCastIsTheSameCast(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Vec3 start = player.position();
        for (boolean glove : new boolean[]{false, true}) for (Spell spell : Spells.taught()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, glove ? new ItemStack(ModItems.ANCIENT_SPELL_GLOVE.get()) : ItemStack.EMPTY);
            double[][] result = new double[2][];
            for (int way = 0; way < 2; way++) {
                Mob target = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(8, 2, 12));
                rest(magic);
                magic.setProgression(500);
                player.setPos(start);
                player.removeAllEffects();
                magic.catalysts().addAll(List.of("skeleton", "zombie"));
                boolean quick = way == 1;
                Spell other = spell == spell("fireball") ? spell("curse") : spell("fireball");
                magic.select(quick ? other : spell);
                if (quick) magic.setQuick(1, spell);
                check(SpellEngine.beginCast(player, quick ? 1 : SpellEngine.MAIN, 5), spell.id() + " was not cast, way " + way);
                if (spell.isChanneled()) {
                    check(magic.channel != null, spell.id() + " has no channel");
                    for (int i = 0; i < 10; i++) SpellEngine.tick(player);
                    SpellEngine.release(player, quick ? 1 : SpellEngine.MAIN, 5);
                    check(magic.channel == null, spell.id() + " goes on after its key went up");
                }
                result[way] = new double[]{magic.mana(), magic.cooldown(spell), magic.naturalMaxMana()};
                check(magic.selected() == (quick ? other : spell), spell.id() + " changed the selection");
                check(!SpellEngine.beginCast(player, SpellEngine.MAIN, 6) || quick, spell.id() + " ignores its cooldown");
                SpellEngine.endChannel(player);
                magic.dash = null;
                magic.select(spell);
                magic.setQuick(1, spell);
                check(!SpellEngine.beginCast(player) && !SpellEngine.beginCast(player, 1, 7), spell.id() + ": the cooldown is not shared");
                target.discard();
            }
            for (int i = 0; i < 3; i++) check(Math.abs(result[0][i] - result[1][i]) < (i == 1 ? 3 : 0.05), spell.id() + " differs: " + Arrays.toString(result[0]) + ", " + Arrays.toString(result[1]));
        }
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void quickCastKeepsTheRules(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        assign(player, 0, "wind_leap");
        assign(player, 1, "curse");
        assign(player, 2, "divine_shield");
        magic.select(spell("lightning_strike"));
        // No pause between different spells.
        check(SpellEngine.beginCast(player, 2, 1) && SpellEngine.beginCast(player, 0, 2), "One slot waits for another");
        check(!SpellEngine.beginCast(player, 0, 3), "Wind Leap twice");
        rest(magic);
        magic.setMana(1);
        check(!SpellEngine.beginCast(player, 2, 4), "Cast without mana");
        near(magic.mana(), 1, "mana after a refusal");

        // What is in the hand, seen with the spell of the slot and not with the selected one
        Object[][] hands = {{Items.DIAMOND_SWORD, false, false}, {Items.BOW, false, false}, {ModItems.ANCIENT_SPELL_GLOVE.get(), true, true}, {ModItems.AETHERIUM_BLADE.get(), true, true}, {ModItems.GODSLAYER.get(), true, true},
                {ModItems.LICH_STAFF.get(), true, false}, {ModItems.DAWNCALLER.get(), false, true}};
        for (Object[] hand : hands) {
            Mob target = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(8, 2, 12));
            rest(magic);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack((Item) hand[0]));
            check(SpellEngine.beginCast(player, 1, 1) == (boolean) hand[1], "Curse with " + hand[0]);
            check(SpellEngine.beginCast(player, 2, 1) == (boolean) hand[2], "Divine Shield with " + hand[0]);
            target.discard();
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        rest(magic);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        check(!SpellEngine.beginCast(player, 2, 1), "Cast behind a raised shield");
        player.stopUsingItem();
        check(SpellEngine.beginCast(player, 2, 1), "The shield is still in the way");

        rest(magic);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.GODSLAYER.get()));
        check(WeaponAbilities.use(player) && SupremeCasting.isPreparing(player), "Annihilation did not begin");
        check(!SpellEngine.beginCast(player, 2, 1), "Cast during Annihilation");
        SupremeCasting.cancel(player);
        rest(magic);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        for (int slot : new int[]{-2, 3, 127}) check(!SpellEngine.beginCast(player, slot, 1), "Slot " + slot + " casts");
        player.setGameMode(GameType.SPECTATOR);
        check(!SpellEngine.beginCast(player, 2, 1) && !assign(player, 2, "curse"), "Spectators cast");
        // A flood of packets stops being heard, until the next tick.
        player.setGameMode(GameType.CREATIVE);
        SpellEngine.tick(player);
        int cast = 0;
        for (int i = 0; i < 100; i++) {
            magic.setShield(0);
            SpellEngine.press(player, 2, i);
            if (magic.shield() > 0) cast++;
        }
        check(cast > 0 && cast < 10, "Cast in one tick: " + cast);
        SpellEngine.tick(player);
        magic.setShield(0);
        SpellEngine.press(player, 2, 200);
        check(magic.shield() > 0, "Not heard any more");
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void quickChannelsEndWithTheirKey(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        assign(player, 0, "radiant_beam");
        assign(player, 1, "wind_leap");
        magic.select(spell("fireball"));
        Runnable begin = () -> {
            SpellEngine.endChannel(player);
            rest(magic);
            SpellEngine.tick(player);
            SpellEngine.press(player, 0, 10);
            check(magic.channel != null && magic.channel.spell == spell("radiant_beam"), "The beam did not begin");
            for (int i = 0; i < 6; i++) SpellEngine.tick(player);
            check(magic.channel != null && magic.cooldown(spell("radiant_beam")) == 0, "The beam did not last");
        };
        begin.run();
        SpellEngine.release(player, 0, 9);
        SpellEngine.release(player, 1, 10);
        SpellEngine.release(player, SpellEngine.MAIN, 10);
        check(magic.channel != null, "Ended by another key or by an old packet");
        check(!SpellEngine.beginCast(player, 1, 11) && !SpellEngine.beginCast(player, SpellEngine.MAIN, 12), "Two casts at once");
        SpellEngine.release(player, 0, 10);
        check(magic.channel == null && magic.cooldown(spell("radiant_beam")) > 0, "The key went up and the beam goes on");

        // Changing the selection of the other button is not its business; everything else ends it.
        begin.run();
        magic.select(spell("curse"));
        SpellEngine.tick(player);
        check(magic.channel != null, "Ended by the selection");
        List<Runnable> endings = List.of(
                () -> assign(player, 0, "wind_gust"),
                () -> magic.setMana(0),
                () -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD)),
                () -> {
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                    player.startUsingItem(InteractionHand.OFF_HAND);
                },
                () -> MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(player, player.level().dimension(), player.level().dimension())),
                () -> MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(player)),
                () -> player.setGameMode(GameType.SPECTATOR));
        for (int i = 0; i < endings.size(); i++) {
            begin.run();
            endings.get(i).run();
            for (int t = 0; t < 6; t++) SpellEngine.tick(player);
            check(magic.channel == null && magic.cooldown(spell("radiant_beam")) > 0, "The beam survives ending " + i);
            player.setGameMode(GameType.SURVIVAL);
            player.stopUsingItem();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            assign(player, 0, "radiant_beam");
        }
        begin.run();
        player.kill();
        check(magic.channel == null, "The beam survives death");
        finish(helper, player);
    }
}
