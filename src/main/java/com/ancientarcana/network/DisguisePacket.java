package com.ancientarcana.network;

import com.ancientarcana.client.ChickenDisguise;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** Tells clients that an entity looks like a chicken for some ticks; zero ends it. */
public record DisguisePacket(int entityId, int ticks) implements Network.Packet {
    public DisguisePacket(FriendlyByteBuf buf) { this(buf.readVarInt(), buf.readVarInt()); }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeVarInt(ticks);
    }

    @Override public void handle(NetworkEvent.Context context) { ChickenDisguise.receive(entityId, ticks); }
}
