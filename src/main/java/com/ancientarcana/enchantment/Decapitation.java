package com.ancientarcana.enchantment;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.registry.ModEnchantments;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Map;

/** Rules of the enchantment that takes the heads of mobs killed with a melee hit. */
public final class Decapitation {
    /** Mobs that have a head item in the game; the others have nothing to drop. */
    private static final Map<EntityType<?>, Item> HEADS = Map.of(
            EntityType.SKELETON, Items.SKELETON_SKULL,
            EntityType.WITHER_SKELETON, Items.WITHER_SKELETON_SKULL,
            EntityType.ZOMBIE, Items.ZOMBIE_HEAD,
            EntityType.CREEPER, Items.CREEPER_HEAD,
            EntityType.PIGLIN, Items.PIGLIN_HEAD);

    private Decapitation() {}

    /** @return the head cut off by the killing blow, or an empty stack */
    public static ItemStack roll(LivingEntity victim, DamageSource source, RandomSource random) {
        Item head = HEADS.get(victim.getType());
        // Only the blow itself counts, not spells, arrows or thorns while holding the weapon.
        if (head == null || !source.is(DamageTypes.PLAYER_ATTACK) || !(source.getDirectEntity() instanceof Player player)) return ItemStack.EMPTY;
        int level = player.getMainHandItem().getEnchantmentLevel(ModEnchantments.DECAPITATION.get());
        return random.nextDouble() < level * AAConfig.enchantPerLevel("decapitation") ? new ItemStack(head) : ItemStack.EMPTY;
    }
}
