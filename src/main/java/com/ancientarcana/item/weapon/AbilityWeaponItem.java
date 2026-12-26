package com.ancientarcana.item.weapon;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Supplier;

/** Weapon with an active ability. It answers to the key of the abilities and to the right button. */
public abstract class AbilityWeaponItem extends SwordItem implements ActiveAbility {
    private final String ability;
    private final boolean sweeps;

    /** @param material what mends it; @param damage shown in the tooltip, fist included; @param speed attacks per second */
    protected AbilityWeaponItem(Supplier<Item> material, String ability, int damage, float speed, int durability, boolean sweeps, Properties properties) {
        super(new ForgeTier(4, durability, 8, 0, 16, BlockTags.NEEDS_DIAMOND_TOOL, () -> Ingredient.of(material.get())), damage - 1, speed - 4, properties);
        this.ability = ability;
        this.sweeps = sweeps;
    }

    @Override public final String ability() { return ability; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // A shield or a meal in the other hand keeps the button for itself.
        if (hand != InteractionHand.MAIN_HAND || !ignoresOffHand() && player.getOffhandItem().getUseAnimation() != UseAnim.NONE) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer server) WeaponAbilities.use(server, hand);
        return InteractionResultHolder.consume(stack);
    }

    protected boolean ignoresOffHand() { return false; }

    /** With one of these in the main hand the other one can neither hold a shield nor cast. */
    public static boolean isTwoHanded(ItemStack stack) { return stack.getItem() instanceof AbilityWeaponItem weapon && weapon.ignoresOffHand(); }

    @Override public boolean canPerformAction(ItemStack stack, ToolAction action) { return (sweeps || action != ToolActions.SWORD_SWEEP) && super.canPerformAction(stack, action); }
    @Override public boolean shouldCauseReequipAnimation(ItemStack old, ItemStack now, boolean slotChanged) { return slotChanged || !old.is(now.getItem()); }
    @Override public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) { describe(tooltip); }
}
