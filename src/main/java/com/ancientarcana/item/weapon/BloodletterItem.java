package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** Dagger of the assassins: it marks, and then the blood of its owner pays for the wound. */
public final class BloodletterItem extends DarkWeaponItem {
    private static final Marks MARKS = new Marks(DustParticleOptions.REDSTONE);

    public BloodletterItem(Properties properties) { super("blood_pact", 7, 2, 2000, false, properties); }

    @Override public Object[] abilityArgs() { return new Object[]{AAConfig.weapon("blood_pact_damage"), AAConfig.weapon("blood_pact_range"), AAConfig.weapon("blood_pact_life")}; }
    @Override public Object[] passiveArgs() { return new Object[]{AAConfig.weapon("bloodletter_mark_seconds")}; }

    @Override
    protected void onChargedBlow(ServerPlayer player, LivingEntity target, float lost) {
        if (!target.isAlive() || !Targeting.canHarm(player, target)) return;
        MARKS.add(player, target, AAConfig.weaponValue("bloodletter_mark_seconds"));
        SpellFx.sound(player.serverLevel(), target.position(), SoundEvents.HONEY_BLOCK_BREAK, 1, 0.6f);
    }

    public static boolean isMarked(Player player, LivingEntity target) { return MARKS.has(player, target); }

    @Nullable
    private static LivingEntity choose(ServerPlayer player) {
        LivingEntity target = MARKS.choose(player, AAConfig.weaponValue("blood_pact_range"));
        return target != null && player.hasLineOfSight(target) ? target : null;
    }

    @Override
    public Component obstacle(ServerPlayer player, ItemStack stack) {
        if (choose(player) == null) return Component.translatable("message.ancientarcana.no_blood_mark");
        return !player.getAbilities().instabuild && player.getHealth() <= AAConfig.weaponValue("blood_pact_life") ? Component.translatable("message.ancientarcana.no_blood") : null;
    }

    /** The life is a price and not a wound: nothing protects from it, and nothing reacts to it. */
    @Override
    public void activate(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        LivingEntity target = choose(player);
        if (target == null) return;
        MARKS.remove(player, target);
        if (!player.getAbilities().instabuild) player.setHealth((float) (player.getHealth() - AAConfig.weaponValue("blood_pact_life")));
        ServerLevel level = player.serverLevel();
        SpellFx.line(level, DustParticleOptions.REDSTONE, player.getBoundingBox().getCenter(), target.getBoundingBox().getCenter(), 0.2);
        SpellFx.around(level, ParticleTypes.DAMAGE_INDICATOR, target, 12, 0.2);
        SpellFx.sound(level, target.position(), SoundEvents.WARDEN_HEARTBEAT, 2, 0.6f);
        Targeting.hurt(player, Element.DARKNESS, target, WeaponAbilities.darkDamage(player, AAConfig.weaponValue("blood_pact_damage")));
    }
}
