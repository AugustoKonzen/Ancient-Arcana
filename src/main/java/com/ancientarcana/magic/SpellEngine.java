package com.ancientarcana.magic;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.network.ManaPacket;
import com.ancientarcana.network.MagicSyncPacket;
import com.ancientarcana.network.Network;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import com.ancientarcana.spell.darkness.ShadowStepSpell;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import com.ancientarcana.spell.Spells;

import javax.annotation.Nullable;
import java.util.List;

/** Server-side authority over casting, channeling, regeneration and learning. */
public final class SpellEngine {
    private SpellEngine() {}

    // ------------------------------------------------------------------ casting

    /** The input of the selected spell; those of Quick Cast are the numbers of their slots. */
    public static final int MAIN = -1;
    /** More presses than this in one tick are not made by fingers. A few may arrive together when the connection stumbles. */
    private static final int MOST_PRESSES = 8;

    /** A casting key went down on the client, which only says which one. */
    public static void press(ServerPlayer player, int input, int session) {
        if (++MagicCapability.get(player).presses <= MOST_PRESSES) beginCast(player, input, session);
    }

    /** A casting key went up. Only the press that began a channel ends it, so other keys and late packets do nothing. */
    public static void release(ServerPlayer player, int input, int session) {
        PlayerMagic.Channel channel = MagicCapability.get(player).channel;
        if (channel != null && channel.input == input && channel.session == session) endChannel(player);
    }

    /** What an input casts now. */
    @Nullable
    private static Spell bound(PlayerMagic magic, int input) {
        return input == MAIN ? magic.selected() : input >= 0 && input < PlayerMagic.QUICK_SLOTS ? magic.quick(input) : null;
    }

    /** A Quick Cast key does not take the button of "use item", so a raised shield or a meal has to be put away first. */
    private static boolean isOccupied(ServerPlayer player, int input) { return input != MAIN && player.isUsingItem(); }

    /** Casts the selected spell. */
    public static boolean beginCast(ServerPlayer player) { return beginCast(player, MAIN, 0); }

    /** Every cast goes through here, whatever asked for it. @return true if a spell was cast or a channel started */
    public static boolean beginCast(ServerPlayer player, int input, int session) {
        PlayerMagic magic = MagicCapability.get(player);
        Spell spell = bound(magic, input);
        if (spell == null || magic.channel != null || magic.dash != null || magic.supreme != null || !CastingFocus.canCast(player, spell) || isOccupied(player, input)) return false;

        boolean creative = player.getAbilities().instabuild;
        if (!creative) {
            if (!magic.knows(spell)) return fail(player, Component.translatable("message.ancientarcana.unknown_spell"));
            int cooldown = magic.cooldown(spell);
            if (cooldown > 0) {
                return fail(player, Component.translatable("message.ancientarcana.cooldown", spell.displayName(), formatSeconds(cooldown)));
            }
        }

        SpellContext ctx = new SpellContext(spell, player, magic);
        double cost = spell.cost(ctx);
        if (!creative && magic.mana() < cost) return fail(player, Component.translatable("message.ancientarcana.no_mana"));

        if (spell.isChanneled()) {
            magic.channel = new PlayerMagic.Channel(spell, input, session);
            if (!spell.startChannel(ctx)) {
                magic.channel = null;
                return false;
            }
            player.swing(InteractionHand.MAIN_HAND, true);
            return true;
        }

        if (!spell.cast(ctx)) return false;
        player.swing(InteractionHand.MAIN_HAND, true);
        spend(player, magic, cost);
        startCooldown(player, magic, spell, spell.completionDelay(ctx));
        sync(player);
        return true;
    }

    /** Ends the current channel, if any, and starts its cooldown. */
    public static void endChannel(ServerPlayer player) {
        PlayerMagic magic = MagicCapability.get(player);
        if (magic.channel == null) return;
        Spell spell = magic.channel.spell;
        magic.channel = null;
        startCooldown(player, magic, spell, 0);
        sync(player);
    }

    private static void startCooldown(ServerPlayer player, PlayerMagic magic, Spell spell, int completionDelay) {
        if (player.getAbilities().instabuild) return;
        magic.setCooldown(spell, completionDelay + MagicStats.cooldownTicks(player, spell));
    }

    /** Pays mana; only mana really consumed counts as practice. */
    public static void spend(ServerPlayer player, PlayerMagic magic, double cost) {
        if (player.getAbilities().instabuild) return;
        double paid = Math.min(cost, magic.mana());
        magic.setMana(magic.mana() - paid);
        magic.addProgression(paid * AAConfig.PRACTICE_RATE.get());
    }

    public static boolean fail(ServerPlayer player, Component message) {
        player.displayClientMessage(message.copy().withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return false;
    }

    public static String formatSeconds(int ticks) {
        return ticks >= 1200 ? String.format("%d:%02d", ticks / 1200, ticks / 20 % 60) : String.format(java.util.Locale.ROOT, "%.1fs", ticks / 20f);
    }

    // ------------------------------------------------------------------ ticking

    public static void tick(ServerPlayer player) {
        PlayerMagic magic = MagicCapability.get(player);
        double max = MagicStats.maxMana(player, magic);
        if (magic.isManaUninitialised()) magic.setMana(max);

        magic.presses = 0;
        dropUnknownSpells(player, magic);
        magic.tickCooldowns();
        if (magic.dash != null) ShadowStepSpell.tickDash(player, magic);
        if (magic.channel != null) tickChannel(player, magic);
        if (magic.supreme != null) SupremeCasting.tick(player, magic);
        Displacement.tickFlight(player, magic);
        if (magic.fallGuard > 0) {
            magic.fallGuard--;
            // The guard ends on landing; the first ticks are skipped because the leap may start on the ground.
            if (++magic.fallGuardAge > 5 && player.onGround()) magic.fallGuard = 0;
        }
        if (magic.shield() > 0 && !player.hasEffect(ModEffects.DIVINE_SHIELD.get())) {
            magic.setShield(0);
            sync(player);
        }

        if (player.isAlive()) magic.setMana(Math.min(max, magic.mana() + MagicStats.regenPerSecond(player, magic) / 20));

        // NaN on the first tick makes this comparison false, hence the explicit check.
        if (player.tickCount % 4 == 0 && (Double.isNaN(magic.lastSyncedMana) || Math.abs(magic.lastSyncedMana - magic.mana()) > 0.01)) {
            magic.lastSyncedMana = magic.mana();
            Network.toPlayer(player, new ManaPacket(magic.mana(), magic.naturalMaxMana() - AAConfig.BASE_MANA.get()));
        }
    }

    /** Creative may use any spell; back in survival or adventure, those that were never learned leave the selection and the slots. A channel of theirs ends with them. */
    private static void dropUnknownSpells(ServerPlayer player, PlayerMagic magic) {
        boolean everySpell = player.getAbilities().instabuild || player.isSpectator();
        Spell spell = magic.selected();
        boolean unknown = spell != null && !everySpell && !magic.knows(spell);
        if (unknown) magic.select(null);
        if (magic.dropInvalidQuick(everySpell) || unknown) sync(player);
    }

    /** Gives a spell to a Quick Cast slot, or empties it with null. @return false if the player may not */
    public static boolean assignQuick(ServerPlayer player, int slot, @Nullable ResourceLocation id) {
        Spell spell = Spells.get(id);
        if (slot < 0 || slot >= PlayerMagic.QUICK_SLOTS || player.isSpectator() || !player.isAlive() || id != null && (spell == null || !available(player).contains(spell))) return false;
        MagicCapability.get(player).setQuick(slot, spell);
        sync(player);
        return true;
    }

    private static void tickChannel(ServerPlayer player, PlayerMagic magic) {
        PlayerMagic.Channel channel = magic.channel;
        if (!CastingFocus.canCast(player, channel.spell) || bound(magic, channel.input) != channel.spell || isOccupied(player, channel.input)) {
            endChannel(player);
            return;
        }
        SpellContext ctx = new SpellContext(channel.spell, player, magic);
        boolean pulse = channel.ticks % AAConfig.CHANNEL_INTERVAL.get() == 0;
        double cost = channel.spell.cost(ctx);
        if (pulse && !ctx.creative() && magic.mana() < cost) {
            endChannel(player);
            return;
        }
        if (!channel.spell.channelTick(ctx, channel.ticks, pulse)) {
            endChannel(player);
            return;
        }
        if (pulse) spend(player, magic, cost);
        channel.ticks++;
    }

    // ------------------------------------------------------------------ learning

    /** Tries to learn a spell, consuming its ingredients. The caller must have validated the scriptorium. */
    public static boolean learn(ServerPlayer player, Spell spell) {
        PlayerMagic magic = MagicCapability.get(player);
        if (magic.knows(spell) || spell.school() == School.UNORTHODOX) return false;
        if (!player.getAbilities().instabuild) {
            if (!meetsRequirements(magic, spell) || !hasIngredients(player.getInventory(), spell)) return false;
            consume(player.getInventory(), spell);
        }
        magic.learn(spell);
        magic.addProgression(spell.studyBonus());
        if (magic.selected() == null) magic.select(spell);
        sync(player);
        return true;
    }

    /** Learns an unorthodox spell from its thome: no requirements, but no study bonus either. @return false if already known */
    public static boolean learnUnorthodox(ServerPlayer player, Spell spell) {
        PlayerMagic magic = MagicCapability.get(player);
        if (spell.school() != School.UNORTHODOX || !magic.learn(spell)) return false;
        if (magic.selected() == null) magic.select(spell);
        sync(player);
        return true;
    }

    /** Checks natural maximum mana (enchantments do not count) and prerequisite spells. */
    public static boolean meetsRequirements(PlayerMagic magic, Spell spell) {
        if (magic.naturalMaxMana() < spell.requiredMana()) return false;
        for (ResourceLocation id : spell.prerequisites()) {
            Spell required = Spells.get(id);
            if (required != null && !magic.knows(required)) return false;
        }
        return true;
    }

    public static int count(Inventory inventory, ItemStack wanted) {
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(wanted.getItem())) count += stack.getCount();
        }
        return count;
    }

    public static boolean hasIngredients(Inventory inventory, Spell spell) {
        for (ItemStack wanted : spell.ingredients()) if (count(inventory, wanted) < wanted.getCount()) return false;
        return true;
    }

    private static void consume(Inventory inventory, Spell spell) {
        for (ItemStack wanted : spell.ingredients()) {
            int remaining = wanted.getCount();
            for (int i = 0; i < inventory.getContainerSize() && remaining > 0; i++) {
                ItemStack stack = inventory.getItem(i);
                if (!stack.is(wanted.getItem())) continue;
                int taken = Math.min(remaining, stack.getCount());
                inventory.removeItem(i, taken);
                remaining -= taken;
            }
        }
        inventory.setChanged();
    }

    /** Spells the player may currently cast. Creative gives all of them, the unorthodox ones included. */
    public static List<Spell> available(net.minecraft.world.entity.player.Player player) {
        PlayerMagic magic = MagicCapability.get(player);
        boolean creative = player.getAbilities().instabuild;
        return Spells.all().stream().filter(s -> creative || magic.knows(s)).toList();
    }

    public static void sync(ServerPlayer player) {
        PlayerMagic magic = MagicCapability.get(player);
        magic.lastSyncedMana = magic.mana();
        Network.toPlayer(player, new MagicSyncPacket(magic.save()));
    }
}
