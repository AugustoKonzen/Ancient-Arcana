package com.ancientarcana.magic;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

public final class Hostility {
    private Hostility() {}

    /** Monsters, and any mob currently fighting the player. Owned creatures are never hostile to their owner. */
    public static boolean isEnemyOf(LivingEntity entity, Player player) {
        if (entity instanceof OwnableEntity owned && player.getUUID().equals(owned.getOwnerUUID())) return false;
        return entity instanceof Enemy || entity instanceof Mob mob && mob.getTarget() == player;
    }
}
