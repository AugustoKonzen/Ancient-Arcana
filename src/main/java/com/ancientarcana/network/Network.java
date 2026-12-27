package com.ancientarcana.network;

import com.ancientarcana.AncientArcana;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Function;

public final class Network {
    /** A self-describing packet. {@link #handle} runs on the main thread. */
    public interface Packet {
        void write(FriendlyByteBuf buf);
        void handle(NetworkEvent.Context context);
    }

    private static final String VERSION = "5";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            AncientArcana.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);
    private static int nextId;

    private Network() {}

    public static void register() {
        add(CastPacket.class, CastPacket::new, NetworkDirection.PLAY_TO_SERVER);
        add(QuickSlotPacket.class, QuickSlotPacket::new, NetworkDirection.PLAY_TO_SERVER);
        add(SelectSpellPacket.class, SelectSpellPacket::new, NetworkDirection.PLAY_TO_SERVER);
        add(LearnSpellPacket.class, LearnSpellPacket::new, NetworkDirection.PLAY_TO_SERVER);
        add(MagicSyncPacket.class, MagicSyncPacket::new, NetworkDirection.PLAY_TO_CLIENT);
        add(ManaPacket.class, ManaPacket::new, NetworkDirection.PLAY_TO_CLIENT);
        add(OpenScriptoriumPacket.class, OpenScriptoriumPacket::new, NetworkDirection.PLAY_TO_CLIENT);
        add(ShadowPacket.class, ShadowPacket::new, NetworkDirection.PLAY_TO_CLIENT);
        add(LaunchPacket.class, LaunchPacket::new, NetworkDirection.PLAY_TO_CLIENT);
        add(DisguisePacket.class, DisguisePacket::new, NetworkDirection.PLAY_TO_CLIENT);
        add(SensesPacket.class, SensesPacket::new, NetworkDirection.PLAY_TO_CLIENT);
        add(RiftPacket.class, RiftPacket::new, NetworkDirection.PLAY_TO_CLIENT);
        add(AbilityPacket.class, AbilityPacket::new, NetworkDirection.PLAY_TO_SERVER);
    }

    private static <T extends Packet> void add(Class<T> type, Function<FriendlyByteBuf, T> decoder, NetworkDirection direction) {
        CHANNEL.messageBuilder(type, nextId++, direction)
                .encoder(Packet::write)
                .decoder(decoder)
                .consumerMainThread((packet, context) -> packet.handle(context.get()))
                .add();
    }

    public static void toServer(Packet packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void toPlayer(ServerPlayer player, Packet packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void toTrackingAndSelf(Entity entity, Packet packet) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), packet);
    }
}
