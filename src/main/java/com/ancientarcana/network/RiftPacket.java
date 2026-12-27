package com.ancientarcana.network;

import com.ancientarcana.client.RiftSight;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** Tells players that a rift is pulling them, for them to see and hear it. */
public record RiftPacket(Step step, int ticks) implements Network.Packet {
    public enum Step {
        /** It takes them in the given ticks, or a little later if the other side is not ready. */
        PULL,
        /** They stepped out, or cannot cross. */
        RELEASE,
        CROSSED
    }

    public RiftPacket(FriendlyByteBuf buf) { this(buf.readEnum(Step.class), buf.readVarInt()); }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeEnum(step);
        buf.writeVarInt(ticks);
    }

    @Override public void handle(NetworkEvent.Context context) { RiftSight.receive(step, ticks); }
}
