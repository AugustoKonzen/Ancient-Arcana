package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.entity.SpellVisual;
import com.ancientarcana.magic.Ground;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.SpellScheduler;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Hammer for both hands: the other one can neither hold a shield nor cast. */
public final class JudgementItem extends LightWeaponItem {
    private static final int DELAY = 20;
    /** Players whose blow being dealt right now was charged; vanilla resets the charge before the item hears of the hit. */
    private static final Map<Player, Boolean> CHARGED = new WeakHashMap<>();
    /** For each marked creature, when the mark of each player ends. */
    private static final Map<LivingEntity, Map<UUID, Long>> MARKS = new WeakHashMap<>();

    public JudgementItem(Properties properties) { super("heavenly_verdict", 16, 0.85f, 2600, false, properties); }

    @Override protected boolean ignoresOffHand() { return true; }
    @Override public Object[] abilityArgs() { return new Object[]{AAConfig.weapon("heavenly_verdict_damage"), AAConfig.weapon("heavenly_verdict_radius"), AAConfig.weapon("heavenly_verdict_range")}; }
    @Override public Object[] passiveArgs() { return new Object[]{AAConfig.weapon("judgement_mark_seconds")}; }

    // ------------------------------------------------------------------ marks

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity target) {
        if (!player.level().isClientSide) CHARGED.put(player, player.getAttackStrengthScale(0.5f) > 0.9f);
        return false;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer player && Boolean.TRUE.equals(CHARGED.remove(player)) && target.isAlive()) mark(player, target);
        return super.hurtEnemy(stack, target, attacker);
    }

    /** Again on the same target only renews it. */
    public static void mark(ServerPlayer player, LivingEntity target) {
        ServerLevel level = player.serverLevel();
        int ticks = (int) (AAConfig.weaponValue("judgement_mark_seconds") * 20);
        Long before = MARKS.computeIfAbsent(target, t -> new HashMap<>()).put(player.getUUID(), level.getGameTime() + ticks);
        SpellFx.sound(level, target.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 0.8f);
        if (before == null || before <= level.getGameTime()) glow(player, target);
    }

    public static boolean isMarked(Player player, LivingEntity target) {
        Map<UUID, Long> marks = MARKS.get(target);
        return marks != null && marks.getOrDefault(player.getUUID(), 0L) > target.level().getGameTime();
    }

    private static void glow(ServerPlayer player, LivingEntity target) {
        if (!target.isAlive() || !isMarked(player, target) || !(target.level() instanceof ServerLevel level)) return;
        SpellFx.ring(level, ParticleTypes.WAX_ON, target.position().add(0, target.getBbHeight() + 0.4, 0), 0.4, 8);
        SpellScheduler.schedule(8, () -> glow(player, target));
    }

    /** The marked creature closest to where the player looks. */
    @Nullable
    private static LivingEntity choose(ServerPlayer player) {
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        return MARKS.keySet().stream().filter(e -> e.level() == player.level() && e.isAlive() && isMarked(player, e)
                        && e.distanceTo(player) <= AAConfig.weaponValue("heavenly_verdict_range") && Targeting.canHarm(player, e))
                .max(Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look))).orElse(null);
    }

    // ------------------------------------------------------------------ verdict

    @Override
    public Component obstacle(ServerPlayer player, ItemStack stack) { return choose(player) == null ? Component.translatable("message.ancientarcana.no_mark") : null; }

    @Override
    public void activate(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        LivingEntity target = choose(player);
        if (target == null) return;
        MARKS.get(target).remove(player.getUUID());
        ServerLevel level = player.serverLevel();
        double radius = AAConfig.weaponValue("heavenly_verdict_radius");
        float damage = WeaponAbilities.lightDamage(player, AAConfig.weaponValue("heavenly_verdict_damage"));
        Vec3 at = new Vec3(target.getX(), Ground.find(level, target.getX(), target.getY(), target.getZ(), 6).orElse(target.getY()), target.getZ());
        level.addFreshEntity(SpellVisual.circle(level, at, DELAY, (float) radius * 2));
        SpellFx.sound(level, at, SoundEvents.BEACON_POWER_SELECT, 1.5f, 0.7f);
        SpellScheduler.schedule(DELAY, () -> {
            level.addFreshEntity(SpellVisual.pillar(level, at, 12, (float) radius * 2));
            SpellFx.sound(level, at, SoundEvents.TRIDENT_THUNDER, 1, 1.4f);
            if (player.isRemoved()) return;
            for (LivingEntity e : WeaponAbilities.around(player, at, radius, e -> WeaponAbilities.isEnemy(player, e) || e == target && Targeting.canHarm(player, e))) {
                Targeting.hurt(player, Element.LIGHT, e, damage);
            }
        });
    }
}
