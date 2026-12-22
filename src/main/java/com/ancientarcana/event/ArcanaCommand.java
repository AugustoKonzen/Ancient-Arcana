package com.ancientarcana.event;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.*;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.Spells;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.function.BiConsumer;

/** Operator tools for balancing: /ancientarcana learnall | learncommon | learnunorthodox | reset | refill | maxmana <value>. */
public final class ArcanaCommand {
    private ArcanaCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ancientarcana").requires(s -> s.hasPermission(2))
                .then(Commands.literal("learnall").executes(c -> teach(c.getSource(), Spells.all())))
                .then(Commands.literal("learncommon").executes(c -> teach(c.getSource(), Spells.taught())))
                .then(Commands.literal("learnunorthodox").executes(c -> teach(c.getSource(), Spells.ofSchool(School.UNORTHODOX))))
                .then(Commands.literal("reset").executes(c -> apply(c.getSource(), (p, m) -> {
                    m.forgetAll();
                    m.setProgression(0);
                    Spells.all().forEach(s -> m.setCooldown(s, 0));
                })))
                .then(Commands.literal("refill").executes(c -> apply(c.getSource(), (p, m) -> {
                    m.setMana(MagicStats.maxMana(p, m));
                    Spells.all().forEach(s -> m.setCooldown(s, 0));
                })))
                .then(Commands.literal("maxmana").then(Commands.argument("value", IntegerArgumentType.integer(0)).executes(c -> {
                    int value = IntegerArgumentType.getInteger(c, "value");
                    return apply(c.getSource(), (p, m) -> m.setProgression(value - AAConfig.BASE_MANA.get()));
                }))));
    }

    private static int teach(CommandSourceStack source, Collection<Spell> spells) throws CommandSyntaxException {
        return apply(source, (p, m) -> spells.forEach(m::learn));
    }

    private static int apply(CommandSourceStack source, BiConsumer<ServerPlayer, PlayerMagic> action) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        action.accept(player, MagicCapability.get(player));
        SpellEngine.sync(player);
        source.sendSuccess(() -> Component.translatable("message.ancientarcana.command_done"), true);
        return 1;
    }
}
