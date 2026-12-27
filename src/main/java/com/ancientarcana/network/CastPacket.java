package com.ancientarcana.network;

import com.ancientarcana.magic.SpellEngine;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * A casting key pressed (true) or released (false). The server knows which spell each input casts, so it is not told.
 *
 * @param input   {@link SpellEngine#MAIN} or a Quick Cast slot
 * @param session number of the press, repeated when it is released
 */
public record CastPacket(int input, int session, boolean pressed) implements Network.Packet {
    public CastPacket(FriendlyByteBuf buf) { this(buf.readByte(), buf.readVarInt(), buf.readBoolean()); }

    @Override public void write(FriendlyByteBuf buf) {
        buf.writeByte(input);
        buf.writeVarInt(session);
        buf.writeBoolean(pressed);
    }

    @Override
    public void handle(NetworkEvent.Context context) {
        ServerPlayer player = context.getSender();
        if (player == null) return;
        if (pressed) SpellEngine.press(player, input, session);
        else SpellEngine.release(player, input, session);
    }
}
