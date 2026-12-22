package com.ancientarcana.item.weapon;

import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.magic.Hostility;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModItems;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Weapon of one affinity. The special effect only answers to fully charged blows, so clicking fast gains nothing.
 * Being a sword keeps every sword enchantment available.
 */
public abstract class ElementalWeaponItem extends SwordItem {
    private static final ForgeTier TIER = new ForgeTier(4, 1900, 8, 0, 16, net.minecraft.tags.BlockTags.NEEDS_DIAMOND_TOOL,
            () -> Ingredient.of(ModItems.ELEMENTAL_ESSENCE.get()));
    /** Players whose blow being dealt right now was charged; vanilla resets the charge before the item hears of the hit. */
    private static final Map<Player, Boolean> CHARGED = new WeakHashMap<>();

    protected final Affinity affinity;
    private final boolean sweeps;
    private Multimap<Attribute, AttributeModifier> modifiers;

    /** @param damage shown in the tooltip, fist included; @param speed attacks per second */
    protected ElementalWeaponItem(Affinity affinity, int damage, float speed, boolean sweeps, Properties properties) {
        super(TIER, damage - 1, speed - 4, properties);
        this.affinity = affinity;
        this.sweeps = sweeps;
    }

    /** A charged blow landed; server side only. */
    protected abstract void onChargedHit(ServerLevel level, ItemStack stack, LivingEntity target, LivingEntity attacker);

    /** Attributes besides damage and speed. */
    protected void addModifiers(ImmutableMultimap.Builder<Attribute, AttributeModifier> builder) {}

    /** Numbers shown in the description. */
    protected abstract Object[] descriptionArgs();

    public final Component description() { return Component.translatable(getDescriptionId() + ".desc", descriptionArgs()); }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        if (slot != EquipmentSlot.MAINHAND) return super.getDefaultAttributeModifiers(slot);
        // Built late because the attributes of Forge may be registered after the items.
        if (modifiers == null) {
            ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
            builder.putAll(super.getDefaultAttributeModifiers(slot));
            addModifiers(builder);
            modifiers = builder.build();
        }
        return modifiers;
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity target) {
        if (!player.level().isClientSide) CHARGED.put(player, player.getAttackStrengthScale(0.5f) > 0.9f);
        return false;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean charged = !(attacker instanceof Player player) || Boolean.TRUE.equals(CHARGED.remove(player));
        if (charged && attacker.level() instanceof ServerLevel level) onChargedHit(level, stack, target, attacker);
        return super.hurtEnemy(stack, target, attacker);
    }

    /** Extra elemental damage, which must not be swallowed by the immunity left by the blow itself. */
    protected final boolean strike(LivingEntity attacker, LivingEntity target, double amount) {
        if (!target.isAlive() || amount <= 0) return false;
        target.invulnerableTime = 0;
        return target.hurt(Targeting.damage(affinity.element, attacker, attacker), (float) amount);
    }

    /** Enemies near a point. Bystanders such as villagers and pets are spared. */
    protected static List<LivingEntity> enemiesAround(LivingEntity attacker, Entity center, double radius) {
        return attacker.level().getEntitiesOfClass(LivingEntity.class, center.getBoundingBox().inflate(radius), e -> e != attacker && e.distanceTo(center) <= radius + e.getBbWidth() / 2
                && (attacker instanceof Player player ? isEnemy(player, e) : e == center));
    }

    protected static boolean isEnemy(Player player, LivingEntity entity) {
        return Targeting.canHarm(player, entity) && (Hostility.isEnemyOf(entity, player) || entity instanceof Player);
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ToolAction action) {
        return (sweeps || action != ToolActions.SWORD_SWEEP) && super.canPerformAction(stack, action);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack old, ItemStack now, boolean slotChanged) {
        return slotChanged || !old.is(now.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(description().copy().withStyle(ChatFormatting.GRAY));
    }
}
