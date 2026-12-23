package com.ancientarcana.network;

import com.ancientarcana.item.weapon.WeaponAbilities;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Key of the weapon abilities pressed. */
public record AbilityPacket() implements Network.Packet {
    public AbilityPacket(FriendlyByteBuf buf) { this(); }

    @Override public void write(FriendlyByteBuf buf) {}

    @Override
    public void handle(NetworkEvent.Context context) {
        ServerPlayer player = context.getSender();
        if (player != null) WeaponAbilities.use(player);
    }
}
