package com.ancientarcana.beyond;

import com.ancientarcana.magic.SpellFx;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What pedestals and altar have in common: only hands put the item there or take it back. */
final class OfferingBlock {
    private OfferingBlock() {}

    static void insert(ServerLevel level, OfferingBlockEntity holder, Player player, ItemStack stack) {
        holder.insert(stack.copyWithCount(1));
        if (!player.getAbilities().instabuild) stack.shrink(1);
        SpellFx.sound(level, Vec3.atCenterOf(holder.getBlockPos()), SoundEvents.AMETHYST_BLOCK_PLACE, 1, 0.8f);
    }

    static void take(ServerLevel level, OfferingBlockEntity holder, Player player, InteractionHand hand) {
        player.setItemInHand(hand, holder.remove());
        SpellFx.sound(level, Vec3.atCenterOf(holder.getBlockPos()), SoundEvents.ITEM_PICKUP, 1, 0.8f);
    }

    static void drop(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof OfferingBlockEntity holder && !holder.item().isEmpty()) net.minecraft.world.level.block.Block.popResource(level, pos, holder.remove());
    }
}
