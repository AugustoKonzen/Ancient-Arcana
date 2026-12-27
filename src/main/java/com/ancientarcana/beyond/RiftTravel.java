package com.ancientarcana.beyond;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.beyond.RiftBuilder.Spot;
import com.ancientarcana.beyond.RiftData.Endpoint;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.network.Network;
import com.ancientarcana.network.RiftPacket;
import com.ancientarcana.registry.BeyondBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.PortalInfo;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** Crossing the rifts, and what else happens to the dimension from one tick to the next. */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID)
public final class RiftTravel {
    private static final int CONTACT = 20, COOLDOWN = 100;
    /** Expires by itself, so no chunk stays loaded because of a portal. */
    private static final TicketType<BlockPos> TICKET = TicketType.create("ancientarcana_rift", Vec3i::compareTo, 200);

    private static final class Contact {
        private int since, last = -10, restUntil;
        /** When the crossing happens, once the rift is pulling. */
        private int ready;
        private boolean mustLeave, pulled;
    }

    /** By entity; the identifier survives the change of dimension. */
    private static final Map<UUID, Contact> CONTACTS = new HashMap<>();

    private RiftTravel() {}

    /** Loads the surroundings of an end for a few seconds, in the background. */
    static void hold(ServerLevel level, Endpoint end) { level.getChunkSource().addRegionTicket(TICKET, new ChunkPos(end.altar), 3, end.altar); }

    // ------------------------------------------------------------------ rifts

    static void touch(ServerLevel level, BlockPos rift, Entity entity) {
        if (!entity.isAlive() || !entity.canChangeDimensions()) return;
        int now = level.getServer().getTickCount();
        Contact contact = CONTACTS.computeIfAbsent(entity.getUUID(), id -> new Contact());
        if (contact.last == now) return; // touches several blocks at once
        boolean entering = now - contact.last > (entity instanceof Player ? 1 : 5); // things at rest do not move every tick
        if (entering) {
            contact.since = now;
            contact.mustLeave = contact.pulled = false;
        }
        contact.last = now;
        if (contact.mustLeave) return;
        if (entity.isPassenger() || entity.isVehicle()) {
            if (entering && entity.isPassenger() && entity instanceof Player player) say(player, "dismount");
            release(contact, entity);
            return;
        }
        RiftData data = RiftData.get(level.getServer());
        RiftData.Passage passage = data.passage(level, rift);
        if (passage == null) {
            level.removeBlock(rift, false);
            release(contact, entity);
            return;
        }
        ServerLevel target = level.getServer().getLevel(passage.to().dimension);
        if (target == null) return;
        if ((now - contact.since) % 100 == 0) hold(target, passage.to());
        if (!contact.pulled) {
            contact.pulled = true;
            contact.ready = Math.max(contact.restUntil, entity instanceof Player ? now + CONTACT : now);
            if (entity instanceof ServerPlayer player) {
                Network.toPlayer(player, new RiftPacket(RiftPacket.Step.PULL, contact.ready - now));
                SpellFx.sound(level, player.position(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.5f, 1.4f);
            }
        }
        if (entity instanceof Player) gather(level, entity, now);
        if (now < contact.ready) return;
        // The other side comes in the background. Only after a while is it worth making everybody wait.
        if (!passage.to().isLoaded(target)) {
            if (now - contact.since < 200) return;
            load(target, passage.to());
        }
        contact.mustLeave = true;
        Vec3 left = entity.position();
        if (!cross(data, passage, target, entity)) {
            release(contact, entity);
            return;
        }
        contact.pulled = false;
        contact.restUntil = now + COOLDOWN;
        if (!(entity instanceof ServerPlayer player)) return;
        Network.toPlayer(player, new RiftPacket(RiftPacket.Step.CROSSED, 0));
        // For those who stay behind.
        SpellFx.sound(level, left, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 0.6f);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, left.x, left.y + 1, left.z, 40, 0.3, 0.6, 0.3, 0.08);
    }

    private static void release(Contact contact, Entity entity) {
        if (contact.pulled && entity instanceof ServerPlayer player) Network.toPlayer(player, new RiftPacket(RiftPacket.Step.RELEASE, 0));
        contact.pulled = false;
    }

    /** Motes that circle whoever is being pulled, rising with each turn. */
    private static void gather(ServerLevel level, Entity entity, int now) {
        for (int i = 0; i < 2; i++) {
            double angle = now * 0.45 + i * Math.PI, height = now % 16 / 16.0 * entity.getBbHeight();
            level.sendParticles(ParticleTypes.END_ROD, entity.getX() + Math.cos(angle) * 0.8, entity.getY() + height, entity.getZ() + Math.sin(angle) * 0.8, 1, 0, 0, 0, 0);
        }
        level.sendParticles(ParticleTypes.PORTAL, entity.getX(), entity.getY(0.5), entity.getZ(), 3, 0.3, 0.5, 0.3, 0.6);
    }

    private static void load(ServerLevel level, Endpoint end) {
        for (BlockPos corner : end.corners()) level.getChunkAt(corner);
    }

    /** @return false if there is no safe place on the other side */
    static boolean cross(RiftData data, RiftData.Passage passage, ServerLevel target, Entity entity) {
        Endpoint to = passage.to();
        // Only what the magic built is mended from afar; the rest is for players to rebuild.
        if (!to.open) {
            if (to.conjured) RiftBuilder.mend(target, to);
            if (to.isComplete(target) && to.isFree(target)) data.open(target, to);
        }
        Spot spot = RiftBuilder.arrival(target, to);
        // Nobody stays in the Beyond because of what happened to the place they came from.
        if (spot == null && to.dimension == Level.OVERWORLD) spot = new Spot(spawn(target), entity.getYRot());
        if (spot == null) {
            if (entity instanceof Player player) say(player, "unsafe");
            return false;
        }
        Level from = entity.level();
        if (entity instanceof ServerPlayer player && to.dimension == RiftData.BEYOND) {
            data.arrived(player, passage.portal());
            if (MagicCapability.get(player).discoverBeyond()) SpellEngine.sync(player);
        }
        return teleport(entity, target, spot) != null && from != target;
    }

    private static Entity teleport(Entity entity, ServerLevel target, Spot spot) {
        Entity moved = entity.changeDimension(target, new ITeleporter() {
            @Override
            public PortalInfo getPortalInfo(Entity traveller, ServerLevel destination, Function<ServerLevel, PortalInfo> vanilla) { return new PortalInfo(spot.pos(), Vec3.ZERO, spot.yaw(), 0); }

            @Override
            public Entity placeEntity(Entity traveller, ServerLevel current, ServerLevel destination, float yaw, Function<Boolean, Entity> reposition) { return reposition.apply(false); }

            @Override public boolean playTeleportSound(ServerPlayer player, ServerLevel source, ServerLevel destination) { return false; }
        });
        if (moved != null) {
            moved.fallDistance = 0;
            if (moved instanceof Player) SpellFx.sound(target, spot.pos(), SoundEvents.ENDERMAN_TELEPORT, 0.6f, 0.6f);
        }
        return moved;
    }

    // ------------------------------------------------------------------ emergency return

    /** Next to the portal by which the player came, whatever is left of it, or else to the spawn of the Overworld. */
    static boolean returnHome(ServerPlayer player) {
        ServerLevel overworld = player.server.overworld();
        Endpoint origin = RiftData.get(player.server).lastOrigin(player);
        Spot spot = null;
        ServerLevel target = origin == null ? null : player.server.getLevel(origin.dimension);
        if (target != null) {
            load(target, origin);
            spot = RiftBuilder.arrival(target, origin);
        }
        if (spot == null) {
            target = overworld;
            spot = new Spot(spawn(overworld), player.getYRot());
        }
        player.stopRiding();
        player.ejectPassengers();
        return teleport(player, target, spot) != null && player.level() == target;
    }

    private static Vec3 spawn(ServerLevel overworld) {
        BlockPos spawn = overworld.getSharedSpawnPos();
        overworld.getChunkAt(spawn);
        BlockPos top = overworld.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn);
        Vec3 safe = RiftBuilder.around(overworld, spawn, 6);
        if (safe == null) safe = RiftBuilder.around(overworld, top, 16);
        return safe == null ? Vec3.atBottomCenterOf(top) : safe;
    }

    static void say(Player player, String key) { player.displayClientMessage(Component.translatable("message.ancientarcana.convergence." + key).withStyle(ChatFormatting.LIGHT_PURPLE), true); }

    // ------------------------------------------------------------------ events

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        RiftData.get(event.getServer()).tick(event.getServer());
        for (ServerLevel level : event.getServer().getAllLevels()) for (ServerPlayer player : List.copyOf(level.players())) {
            if (!player.isSpectator()) BlockPos.betweenClosedStream(player.getBoundingBox().deflate(0.001)).filter(p -> level.isLoaded(p) && level.getBlockState(p).is(BeyondBlocks.ARCANE_RIFT.get())).findFirst()
                    .ifPresent(p -> touch(level, p.immutable(), player));
            Contact contact = CONTACTS.get(player.getUUID());
            if (contact != null && contact.last != event.getServer().getTickCount()) release(contact, player); // stepped out, died...
        }
        int now = event.getServer().getTickCount();
        if (now % 200 == 0) CONTACTS.values().removeIf(c -> now - c.last > 200 && now > c.restUntil);
    }

    /** The weather is that of the Overworld, and none of it reaches the Beyond. */
    @SubscribeEvent
    public static void weather(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.level.dimension() != RiftData.BEYOND || event.level.isClientSide || event.level.getRainLevel(1) == 0) return;
        event.level.setRainLevel(0);
        event.level.setThunderLevel(0);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { CONTACTS.clear(); }
}
