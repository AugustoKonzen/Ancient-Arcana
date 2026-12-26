package com.ancientarcana.item.weapon;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.SpellScheduler;
import com.ancientarcana.magic.Targeting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Marks that a weapon leaves on creatures: one for each player, and one more blow only renews it. */
final class Marks {
    /** For each marked creature, when the mark of each player ends. */
    private final Map<LivingEntity, Map<UUID, Long>> marks = new WeakHashMap<>();
    private final ParticleOptions particle;

    Marks(ParticleOptions particle) { this.particle = particle; }

    void add(ServerPlayer player, LivingEntity target, double seconds) {
        long now = player.level().getGameTime();
        Long before = marks.computeIfAbsent(target, t -> new HashMap<>()).put(player.getUUID(), now + (int) (seconds * 20));
        if (before == null || before <= now) glow(player, target);
    }

    boolean has(Player player, LivingEntity target) {
        Map<UUID, Long> own = marks.get(target);
        return own != null && own.getOrDefault(player.getUUID(), 0L) > target.level().getGameTime();
    }

    void remove(Player player, LivingEntity target) {
        Map<UUID, Long> own = marks.get(target);
        if (own != null) own.remove(player.getUUID());
    }

    /** The marked creature closest to where the player looks. */
    @Nullable
    LivingEntity choose(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        return marks.keySet().stream().filter(e -> e.level() == player.level() && e.isAlive() && has(player, e) && e.distanceTo(player) <= range && Targeting.canHarm(player, e))
                .max(Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look))).orElse(null);
    }

    private void glow(ServerPlayer player, LivingEntity target) {
        if (!target.isAlive() || !has(player, target) || !(target.level() instanceof ServerLevel level)) return;
        SpellFx.ring(level, particle, target.position().add(0, target.getBbHeight() + 0.4, 0), 0.4, 8);
        SpellScheduler.schedule(8, () -> glow(player, target));
    }
}
