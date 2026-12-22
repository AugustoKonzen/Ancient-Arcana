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

import java.util.List;
import com.ancientarcana.spell.Spells;

/** Server-side authority over casting, channeling, regeneration and learning. */
public final class SpellEngine {
    private SpellEngine() {}

    // ------------------------------------------------------------------ casting

    /** The player pressed the cast key. @return true if a spell was cast or a channel started */
    public static boolean beginCast(ServerPlayer player) {
        PlayerMagic magic = MagicCapability.get(player);
        Spell spell = magic.selected();
        if (spell == null || magic.channel != null || magic.dash != null || !CastingFocus.canCast(player)) return false;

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
            magic.channel = new PlayerMagic.Channel(spell);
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
    private static void spend(ServerPlayer player, PlayerMagic magic, double cost) {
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

        dropUnknownSelection(player, magic);
        magic.tickCooldowns();
        if (magic.dash != null) ShadowStepSpell.tickDash(player, magic);
        if (magic.channel != null) tickChannel(player, magic);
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

    /** Creative may select any spell; back in survival or adventure, one that was never learned is deselected. */
    private static void dropUnknownSelection(ServerPlayer player, PlayerMagic magic) {
        Spell spell = magic.selected();
        if (spell == null || magic.knows(spell) || player.getAbilities().instabuild || player.isSpectator()) return;
        endChannel(player);
        magic.select(null);
        sync(player);
    }

    private static void tickChannel(ServerPlayer player, PlayerMagic magic) {
        PlayerMagic.Channel channel = magic.channel;
        if (!CastingFocus.canCast(player) || magic.selected() != channel.spell) {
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
