package com.ancientarcana.item.weapon;

import com.ancientarcana.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.WeakHashMap;

/** Weapon of Darkness. Its passive effect needs a charged blow. */
public abstract class DarkWeaponItem extends AbilityWeaponItem {
    /** Health of the target of the charged blow being dealt right now; vanilla resets the charge before the item hears of the hit. */
    private static final Map<Player, Float> CHARGED = new WeakHashMap<>();

    protected DarkWeaponItem(String ability, int damage, float speed, int durability, boolean sweeps, Properties properties) {
        super(() -> ModItems.SOUL_CRYSTAL.get(), ability, damage, speed, durability, sweeps, properties);
    }

    @Override
    public final boolean onLeftClickEntity(ItemStack stack, Player player, Entity target) {
        noteCharge(player, target);
        return false;
    }

    /** To be called when a blow begins, by any weapon that asks {@link #isCharged}. */
    static void noteCharge(Player player, Entity target) {
        if (player.level().isClientSide) return;
        CHARGED.remove(player);
        if (target instanceof LivingEntity living && player.getAttackStrengthScale(0.5f) > 0.9f) CHARGED.put(player, living.getHealth());
    }

    static void forgetCharge(LivingEntity player) { if (player instanceof Player) CHARGED.remove(player); }

    /** Whether the blow that the player is dealing was charged. */
    public static boolean isCharged(Player player) { return CHARGED.containsKey(player); }

    @Override
    public final boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer player) {
            Float before = CHARGED.remove(player);
            if (before != null) onChargedBlow(player, target, Math.max(0, before - target.getHealth()));
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    /** @param lost life that the blow really took */
    protected void onChargedBlow(ServerPlayer player, LivingEntity target, float lost) {}
}
