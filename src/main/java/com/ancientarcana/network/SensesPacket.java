package com.ancientarcana.network;

import com.ancientarcana.client.ClientSenses;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** Disturbs the sight or hearing of the receiver for some ticks. */
public record SensesPacket(Kind kind, int ticks) implements Network.Packet {
    public enum Kind { FLASH, UPSIDE_DOWN }

    public SensesPacket(FriendlyByteBuf buf) { this(buf.readEnum(Kind.class), buf.readVarInt()); }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeEnum(kind);
        buf.writeVarInt(ticks);
    }

    @Override public void handle(NetworkEvent.Context context) { ClientSenses.receive(kind, ticks); }
}
