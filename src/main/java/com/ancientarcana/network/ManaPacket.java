package com.ancientarcana.network;

import com.ancientarcana.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** Lightweight update sent while mana changes. */
public record ManaPacket(double mana, double progression) implements Network.Packet {
    public ManaPacket(FriendlyByteBuf buf) { this(buf.readDouble(), buf.readDouble()); }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeDouble(mana);
        buf.writeDouble(progression);
    }

    @Override public void handle(NetworkEvent.Context context) { ClientHooks.receiveMana(mana, progression); }
}
