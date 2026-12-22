package com.ancientarcana.network;

import com.ancientarcana.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

/** Changes the receiver's own velocity. The vanilla packet stops at 3.9 blocks per tick. */
public record LaunchPacket(Vec3 velocity, boolean verticalOnly) implements Network.Packet {
    public LaunchPacket(FriendlyByteBuf buf) { this(new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readBoolean()); }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeDouble(velocity.x);
        buf.writeDouble(velocity.y);
        buf.writeDouble(velocity.z);
        buf.writeBoolean(verticalOnly);
    }

    @Override public void handle(NetworkEvent.Context context) { ClientHooks.receiveLaunch(velocity, verticalOnly); }
}
