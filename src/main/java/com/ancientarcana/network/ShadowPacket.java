package com.ancientarcana.network;

import com.ancientarcana.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** Tells clients that a player is a shadow (not rendered) for some ticks. */
public record ShadowPacket(int entityId, int ticks) implements Network.Packet {
    public ShadowPacket(FriendlyByteBuf buf) { this(buf.readVarInt(), buf.readVarInt()); }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeVarInt(ticks);
    }

    @Override public void handle(NetworkEvent.Context context) { ClientHooks.receiveShadow(entityId, ticks); }
}
