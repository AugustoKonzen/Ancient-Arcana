package com.ancientarcana.network;

import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.Spells;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public record SelectSpellPacket(ResourceLocation spell) implements Network.Packet {
    public SelectSpellPacket(FriendlyByteBuf buf) { this(buf.readResourceLocation()); }

    @Override public void write(FriendlyByteBuf buf) { buf.writeResourceLocation(spell); }

    @Override
    public void handle(NetworkEvent.Context context) {
        ServerPlayer player = context.getSender();
        Spell chosen = Spells.get(spell);
        if (player == null || chosen == null || !SpellEngine.available(player).contains(chosen)) return;
        SpellEngine.endChannel(player);
        MagicCapability.get(player).select(chosen);
        SpellEngine.sync(player);
    }
}
