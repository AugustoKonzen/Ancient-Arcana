package com.ancientarcana.magic;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.entity.SpellVisual;
import com.ancientarcana.item.weapon.GodslayerItem;
import com.ancientarcana.item.weapon.WeaponAbilities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The abilities of the Godslayer in the hands of a player. They are prepared for seconds, in the open, and paid only when they happen.
 * Their costs, cooldowns and damage are not touched by enchantments or armor. The cooldowns belong to the player, so another sword does not help.
 */
public final class SupremeCasting {
    /** Pause between the two, and after giving up. */
    private static final int LOCK = 100, CANCELLED = 20;
    /** How far the center of the Judgement may be left behind. */
    private static final double LEASH = 2;
    private static final int WEAKNESS = 600, SLOWNESS = 300;

    public enum Art {
        ANNIHILATION("annihilation"), JUDGEMENT(GodslayerItem.SECOND);

        private final String key;

        Art(String key) { this.key = key; }

        public ResourceLocation id() { return AncientArcana.id("ability/" + key); }
        MutableComponent title() { return Component.translatable("ability.ancientarcana." + key); }
        /** Least mana it takes. */
        public double mana() { return AAConfig.weaponValue(key + "_mana"); }
        public int cooldown() { return (int) Math.round(AAConfig.weaponValue(key + "_cooldown_seconds") * 20); }
        public int preparation() { return Math.max(1, (int) Math.round(AAConfig.weaponValue(key + "_preparation_seconds") * 20)); }
    }

    static final class Preparation {
        private final Art art;
        private final ItemStack sword;
        private final ServerLevel level;
        private final Vec3 center;
        private final SpellVisual[] visuals;
        private int ticks;

        private Preparation(Art art, ServerPlayer player) {
            this.art = art;
            sword = player.getMainHandItem();
            level = player.serverLevel();
            center = player.position();
            visuals = art == Art.JUDGEMENT ? SupremeArts.circles(level, center, player.getYRot(), art.preparation()) : new SpellVisual[0];
        }
    }

    private SupremeCasting() {}

    public static boolean isPreparing(ServerPlayer player) { return MagicCapability.get(player).supreme != null; }

    public static boolean begin(ServerPlayer player, Art art) {
        PlayerMagic magic = MagicCapability.get(player);
        if (magic.supreme != null || magic.channel != null || magic.dash != null || !(player.getMainHandItem().getItem() instanceof GodslayerItem)) return false;
        boolean creative = player.getAbilities().instabuild;
        int cooldown = magic.cooldown(art.id());
        if (!creative && cooldown > 0) return SpellEngine.fail(player, Component.translatable("message.ancientarcana.cooldown", art.title(), SpellEngine.formatSeconds(cooldown)));
        if (!creative && magic.mana() < art.mana()) return SpellEngine.fail(player, Component.translatable("message.ancientarcana.no_mana"));
        magic.supreme = new Preparation(art, player);
        player.displayClientMessage(art.title().withStyle(ChatFormatting.GOLD), true);
        player.swing(InteractionHand.MAIN_HAND, true);
        return true;
    }

    /** Without damage, cost or real cooldown. */
    public static void cancel(ServerPlayer player) {
        PlayerMagic magic = MagicCapability.get(player);
        Preparation preparation = magic.supreme;
        if (preparation == null) return;
        magic.supreme = null;
        for (SpellVisual visual : preparation.visuals) visual.discard();
        if (!player.getAbilities().instabuild) magic.setCooldown(preparation.art.id(), Math.max(CANCELLED, magic.cooldown(preparation.art.id())));
        SpellFx.sound(player.serverLevel(), player.position(), SoundEvents.FIRE_EXTINGUISH, 1, 0.7f);
        SpellEngine.sync(player);
    }

    static void tick(ServerPlayer player, PlayerMagic magic) {
        Preparation preparation = magic.supreme;
        Art art = preparation.art;
        boolean creative = player.getAbilities().instabuild;
        boolean valid = player.isAlive() && !player.isSpectator() && player.getMainHandItem() == preparation.sword && player.level() == preparation.level && (creative || magic.mana() >= art.mana())
                && (art != Art.JUDGEMENT || player.position().distanceTo(preparation.center) <= LEASH);
        if (!valid) {
            cancel(player);
            return;
        }
        ServerLevel level = preparation.level;
        int length = art.preparation();
        double progress = (double) ++preparation.ticks / length;
        if (art == Art.ANNIHILATION) SupremeArts.gather(level, player, preparation.ticks, progress);
        else SupremeArts.converge(level, preparation.center, preparation.ticks, progress);
        if (preparation.ticks < length) return;

        magic.supreme = null;
        if (art == Art.ANNIHILATION) SupremeArts.annihilate(level, player, player.getYRot(), player.getXRot(), (float) SupremeArts.annihilationDamage(), e -> isVictim(player, e));
        else {
            SupremeArts.judge(level, player, preparation.center, (float) SupremeArts.judgementDamage(), e -> isVictim(player, e));
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS, 3));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOWNESS, 1));
        }
        player.swing(InteractionHand.MAIN_HAND, true);
        if (!creative) {
            SpellEngine.spend(player, magic, art == Art.JUDGEMENT ? magic.mana() : art.mana());
            for (Art each : Art.values()) magic.setCooldown(each.id(), Math.max(magic.cooldown(each.id()), each == art ? art.cooldown() : LOCK));
        }
        SpellEngine.sync(player);
    }

    /** Everything that is not on the side of the player, whether it fights or not. */
    private static boolean isVictim(ServerPlayer player, LivingEntity entity) { return !WeaponAbilities.isAlly(player, entity) && Targeting.canHarm(player, entity); }
}
