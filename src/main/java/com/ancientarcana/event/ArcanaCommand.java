package com.ancientarcana.event;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.*;
import com.ancientarcana.spell.Spells;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Operator tools for balancing: /ancientarcana learnall | reset | refill | maxmana <value>. */
public final class ArcanaCommand {
    private ArcanaCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ancientarcana").requires(s -> s.hasPermission(2))
                .then(Commands.literal("learnall").executes(c -> apply(c.getSource(), (p, m) -> Spells.all().forEach(m::learn))))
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

    private static int apply(CommandSourceStack source, java.util.function.BiConsumer<ServerPlayer, PlayerMagic> action)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        action.accept(player, MagicCapability.get(player));
        SpellEngine.sync(player);
        source.sendSuccess(() -> Component.translatable("message.ancientarcana.command_done"), true);
        return 1;
    }
}
