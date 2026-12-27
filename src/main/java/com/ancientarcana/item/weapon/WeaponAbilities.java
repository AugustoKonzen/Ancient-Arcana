package com.ancientarcana.item.weapon;

import com.ancientarcana.magic.Hostility;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.MagicStats;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SupremeCasting;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Predicate;

/** Rules shared by every weapon with an active ability. The server decides, and the cooldowns belong to the player, not to the item. */
public final class WeaponAbilities {
    private WeaponAbilities() {}

    /** The key was pressed. A shield being held up goes first, then the main hand. */
    public static boolean use(ServerPlayer player) {
        InteractionHand first = player.isUsingItem() ? player.getUsedItemHand() : InteractionHand.MAIN_HAND;
        InteractionHand second = first == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        for (InteractionHand hand : new InteractionHand[]{first, second}) {
            if (player.getItemInHand(hand).getItem() instanceof ActiveAbility) return use(player, hand);
        }
        return false;
    }

    public static boolean use(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof ActiveAbility item) || !player.isAlive() || player.isSpectator()) return false;
        // The off hand is of no use to a two-handed weapon.
        if (hand == InteractionHand.OFF_HAND && (AbilityWeaponItem.isTwoHanded(player.getMainHandItem()) || !(item instanceof AegisOfDawnItem))) return false;
        PlayerMagic magic = MagicCapability.get(player);
        if (magic.dash != null || SupremeCasting.isPreparing(player)) return false;
        if (item instanceof GodslayerItem) return SupremeCasting.begin(player, player.isShiftKeyDown() ? SupremeCasting.Art.JUDGEMENT : SupremeCasting.Art.ANNIHILATION);
        boolean creative = player.getAbilities().instabuild;
        int cooldown = magic.cooldown(item.abilityId());
        if (!creative && cooldown > 0) return SpellEngine.fail(player, Component.translatable("message.ancientarcana.cooldown", item.abilityName(), SpellEngine.formatSeconds(cooldown)));
        Component obstacle = item.obstacle(player, stack);
        if (obstacle != null) return SpellEngine.fail(player, obstacle);
        double cost = item.mana() * MagicStats.costMultiplier(player);
        if (!creative && magic.mana() < cost) return SpellEngine.fail(player, Component.translatable("message.ancientarcana.no_mana"));

        item.activate(player, stack, hand);
        player.swing(hand, true);
        if (!creative) {
            SpellEngine.spend(player, magic, cost);
            magic.setCooldown(item.abilityId(), item.cooldownTicks());
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
        SpellEngine.sync(player);
        return true;
    }

    /** Damage of an ability of Light; blows with the weapon do not grow with magic. */
    static float lightDamage(Player player, double base) { return (float) (base * MagicStats.powerMultiplier(player, School.LIGHT, Element.LIGHT)); }
    /** The same for those of Darkness. */
    static float darkDamage(Player player, double base) { return (float) (base * MagicStats.powerMultiplier(player, School.DARKNESS, Element.DARKNESS)); }

    /** The player, their creatures, and the team if there is one. */
    public static boolean isAlly(Player player, LivingEntity entity) {
        return entity == player || entity instanceof OwnableEntity owned && player.getUUID().equals(owned.getOwnerUUID()) || player.isAlliedTo(entity);
    }

    public static boolean isEnemy(Player player, LivingEntity entity) {
        return !isAlly(player, entity) && Targeting.canHarm(player, entity) && (entity instanceof Player || Hostility.isEnemyOf(entity, player));
    }

    /** Light never heals the undead, not even those that are allies. */
    public static boolean canHeal(Player player, LivingEntity entity) {
        return entity.isAlive() && !entity.isSpectator() && isAlly(player, entity) && entity.getMobType() != MobType.UNDEAD && !(entity instanceof ArmorStand);
    }

    static List<LivingEntity> around(Player player, net.minecraft.world.phys.Vec3 center, double radius, Predicate<LivingEntity> filter) {
        return player.level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(center, center).inflate(radius, 3, radius),
                e -> e.position().subtract(center).horizontalDistance() <= radius + e.getBbWidth() / 2 && filter.test(e));
    }
}
