package com.ancientarcana.network;

import com.ancientarcana.magic.SpellEngine;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Cast key pressed (true) or released (false). */
public record CastPacket(boolean pressed) implements Network.Packet {
    public CastPacket(FriendlyByteBuf buf) { this(buf.readBoolean()); }

    @Override public void write(FriendlyByteBuf buf) { buf.writeBoolean(pressed); }

    @Override
    public void handle(NetworkEvent.Context context) {
        ServerPlayer player = context.getSender();
        if (player == null) return;
        if (pressed) SpellEngine.beginCast(player);
        else SpellEngine.endChannel(player);
    }
}
