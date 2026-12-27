package com.ancientarcana.network;

import com.ancientarcana.magic.SpellEngine;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import javax.annotation.Nullable;

/** Asks to put a spell in a Quick Cast slot, or to empty it. The answer is the usual sync. */
public record QuickSlotPacket(int slot, @Nullable ResourceLocation spell) implements Network.Packet {
    public QuickSlotPacket(FriendlyByteBuf buf) { this(buf.readByte(), buf.readNullable(FriendlyByteBuf::readResourceLocation)); }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeByte(slot);
        buf.writeNullable(spell, FriendlyByteBuf::writeResourceLocation);
    }

    @Override
    public void handle(NetworkEvent.Context context) {
        ServerPlayer player = context.getSender();
        if (player != null) SpellEngine.assignQuick(player, slot, spell);
    }
}
