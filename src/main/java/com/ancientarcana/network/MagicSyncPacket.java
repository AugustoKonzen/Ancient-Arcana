package com.ancientarcana.network;

import com.ancientarcana.client.ClientHooks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** Full copy of the player's magic state. */
public record MagicSyncPacket(CompoundTag data) implements Network.Packet {
    public MagicSyncPacket(FriendlyByteBuf buf) { this(buf.readNbt()); }

    @Override public void write(FriendlyByteBuf buf) { buf.writeNbt(data); }

    @Override public void handle(NetworkEvent.Context context) { ClientHooks.receiveMagic(data); }
}
