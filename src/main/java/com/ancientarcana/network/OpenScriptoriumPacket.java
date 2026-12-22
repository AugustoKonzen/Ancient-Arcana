package com.ancientarcana.network;

import com.ancientarcana.client.ClientHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

public record OpenScriptoriumPacket(BlockPos pos) implements Network.Packet {
    public OpenScriptoriumPacket(FriendlyByteBuf buf) { this(buf.readBlockPos()); }

    @Override public void write(FriendlyByteBuf buf) { buf.writeBlockPos(pos); }

    @Override public void handle(NetworkEvent.Context context) { ClientHooks.openScriptorium(pos); }
}
