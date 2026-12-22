package com.ancientarcana.magic;

import com.ancientarcana.network.LaunchPacket;
import com.ancientarcana.network.Network;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.EnumSet;
import java.util.List;

/** Moves creatures and players in ways the game does not expect: throws, swaps, random teleports and burials. */
public final class Displacement {
    /** Ticks a thrown player may spend in the air before the server suspects flying. */
    private static final int FLIGHT_GRACE = 200;

    /** Slower than this (blocks per tick) the server never complains. */
    private static final double FAST = 5;
    /** Ticks to wait for the client to start moving. */
    private static final int LATENCY = 40;
    /** ServerGamePacketListenerImpl.aboveGroundTickCount */
    private static final Field FLOATING_TICKS = ObfuscationReflectionHelper.findField(ServerGamePacketListenerImpl.class, "f_9737_");

    private Displacement() {}

    // ------------------------------------------------------------------ throwing

    /** Replaces the velocity of the target, without the speed limit of the vanilla packet. */
    public static void launch(LivingEntity target, Vec3 velocity) {
        dismount(target);
        target.setOnGround(false);
        target.setDeltaMovement(velocity);
        target.hasImpulse = true;
        if (target instanceof ServerPlayer player) {
            PlayerMagic magic = MagicCapability.get(player);
            magic.flightGrace = FLIGHT_GRACE;
            magic.flightSpeed = velocity;
            magic.flightFrom = null;
            Network.toPlayer(player, new LaunchPacket(velocity, false));
        }
    }

    /** Sets only the vertical speed; called every tick to lift the target. */
    public static void lift(LivingEntity target, double speed) {
        dismount(target);
        Vec3 now = target.getDeltaMovement();
        target.setOnGround(false);
        target.setDeltaMovement(now.x, speed, now.z);
        target.hasImpulse = true;
        target.resetFallDistance();
        if (target instanceof ServerPlayer player) {
            MagicCapability.get(player).flightGrace = 20;
            Network.toPlayer(player, new LaunchPacket(new Vec3(0, speed, 0), true));
        }
    }

    /** Initial vertical speed that makes a creature rise about this many blocks, given gravity and air drag. */
    public static double speedToRise(double height) {
        double low = 0, high = 200;
        for (int i = 0; i < 40; i++) {
            double middle = (low + high) / 2, risen = 0;
            for (double v = middle; v > 0; v = (v - 0.08) * 0.98) risen += v;
            if (risen < height) low = middle;
            else high = middle;
        }
        return high;
    }

    /** Before the vanilla tick: the client moves its own player, so the server need not simulate a very fast flight. */
    public static void beforeFlightTick(ServerPlayer player) {
        if (MagicCapability.get(player).flightSpeed != null) player.setDeltaMovement(Vec3.ZERO);
    }

    /**
     * Keeps the server from undoing a throw as cheating: hovering while rising, and moving faster than the speed the
     * server knows about. That speed follows the movement really received from the client.
     */
    static void tickFlight(ServerPlayer player, PlayerMagic magic) {
        if (magic.flightGrace <= 0) return;
        magic.flightGrace--;
        try {
            FLOATING_TICKS.setInt(player.connection, 0);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        if (magic.flightSpeed == null) return;
        Vec3 moved = magic.flightFrom == null ? Vec3.ZERO : player.position().subtract(magic.flightFrom);
        magic.flightFrom = player.position();
        boolean started = moved.lengthSqr() > magic.flightSpeed.lengthSqr() / 4;
        // Until the client answers, wait for it; from then on, use what it does.
        if (started) magic.flightSpeed = moved;
        else if (magic.flightGrace < FLIGHT_GRACE - LATENCY) magic.flightSpeed = null;
        if (magic.flightSpeed != null && magic.flightSpeed.length() < FAST) magic.flightSpeed = null;
        // Three times the speed, because a late client may send several ticks of movement at once.
        if (magic.flightSpeed != null) player.setDeltaMovement(magic.flightSpeed.scale(3));
    }

    // ------------------------------------------------------------------ teleporting


    /** Instant move that keeps rotation and momentum. */
    public static void teleport(LivingEntity target, Vec3 to) {
        dismount(target);
        if (target instanceof ServerPlayer player) {
            player.connection.teleport(to.x, to.y, to.z, player.getYRot(), player.getXRot(), EnumSet.allOf(RelativeMovement.class));
        } else {
            target.teleportTo(to.x, to.y, to.z);
        }
    }

    public static boolean fits(LivingEntity entity, Vec3 feet) {
        AABB box = entity.getDimensions(entity.getPose()).makeBoundingBox(feet).deflate(1.0E-3);
        return entity.level().noCollision(entity, box) && entity.level().getBlockStates(box).noneMatch(s -> s.getFluidState().is(FluidTags.LAVA));
    }

    /** A random place with a floor where the entity fits. Only looks at loaded chunks, so it never stalls the server. */
    @Nullable
    public static Vec3 randomSpot(LivingEntity entity, double radius, int vertical) {
        ServerLevel level = (ServerLevel) entity.level();
        RandomSource random = entity.getRandom();
        int bottom = level.getMinBuildHeight() + 1, top = level.getMinBuildHeight() + level.getLogicalHeight() - 2;
        for (int attempt = 0; attempt < 100; attempt++) {
            double dx = (random.nextDouble() * 2 - 1) * radius, dz = (random.nextDouble() * 2 - 1) * radius;
            if (dx * dx + dz * dz > radius * radius || dx * dx + dz * dz < radius * radius / 64) continue;
            int start = Mth.clamp(entity.getBlockY() + random.nextInt(vertical * 2 + 1) - vertical, bottom, top);
            BlockPos.MutableBlockPos pos = BlockPos.containing(entity.getX() + dx, start, entity.getZ() + dz).mutable();
            if (!level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos)) continue;
            for (int i = 0; i <= vertical * 2 && pos.getY() >= bottom; i++, pos.move(0, -1, 0)) {
                if (!solid(level, pos.below())) continue;
                Vec3 feet = Vec3.atBottomCenterOf(pos);
                if (fits(entity, feet)) return feet;
                if (random.nextBoolean()) break; // do not always prefer the topmost floor
            }
        }
        return null;
    }

    public static boolean teleportRandomly(LivingEntity target, double radius, int vertical) {
        Vec3 spot = randomSpot(target, radius, vertical);
        if (spot == null) return false;
        teleport(target, spot);
        target.resetFallDistance();
        return true;
    }

    /** Swaps two entities. @return false if one of them would not fit */
    public static boolean swap(LivingEntity a, LivingEntity b) {
        Vec3 first = a.position(), second = b.position();
        if (!fits(a, second) || !fits(b, first)) return false;
        teleport(a, second);
        teleport(b, first);
        return true;
    }

    // ------------------------------------------------------------------ burying

    /** Moves the target into a pocket under solid ground, digging it if needed. @return false if there is no such place */
    public static boolean bury(LivingEntity target, ServerPlayer digger) {
        ServerLevel level = digger.serverLevel();
        BlockPos feet = target.blockPosition();
        int height = Mth.ceil(target.getBbHeight());
        boolean narrow = target.getBbWidth() <= 1;
        double x = narrow ? feet.getX() + 0.5 : target.getX(), z = narrow ? feet.getZ() + 0.5 : target.getZ();
        for (int depth = height + 3; depth <= height + 10; depth++) {
            int y = feet.getY() - depth;
            if (y <= level.getMinBuildHeight() + 1) return false;
            AABB box = target.getDimensions(target.getPose()).makeBoundingBox(x, y, z).deflate(1.0E-3);
            List<BlockPos> pocket = cells(box);
            boolean closed = cells(box.move(0, -1, 0).setMaxY(y - 0.5)).stream().allMatch(p -> solid(level, p))
                    && cells(box.setMinY(y + height + 0.5).setMaxY(y + height + 0.6)).stream().allMatch(p -> solid(level, p));
            // Water or lava next to the pocket would flood it.
            boolean dry = cells(box.inflate(1)).stream().allMatch(p -> level.getFluidState(p).isEmpty());
            if (!closed || !dry || !pocket.stream().allMatch(p -> diggable(level, p, digger))) continue;
            for (BlockPos p : pocket) if (!level.getBlockState(p).isAir()) level.destroyBlock(p, true, digger);
            teleport(target, new Vec3(x, y, z));
            target.resetFallDistance();
            return true;
        }
        return false;
    }

    private static List<BlockPos> cells(AABB box) {
        return BlockPos.betweenClosedStream(box).map(BlockPos::immutable).toList();
    }

    private static boolean solid(ServerLevel level, BlockPos pos) {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private static boolean diggable(ServerLevel level, BlockPos pos, ServerPlayer digger) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.getDestroySpeed(level, pos) >= 0 && !state.hasBlockEntity() && level.mayInteract(digger, pos);
    }

    private static void dismount(Entity target) {
        target.stopRiding();
        // A mount steered by a player only moves on that player's client.
        if (target.getControllingPassenger() instanceof ServerPlayer) target.ejectPassengers();
    }
}
