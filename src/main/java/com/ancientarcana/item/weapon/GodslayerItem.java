package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Sword of The First Arcanist, who holds this very item. It never wears out. Its two abilities take time, so SupremeCasting and not
 * WeaponAbilities looks after them; EndgameEvents opens the armor of whoever its charged blows hit.
 */
public final class GodslayerItem extends ArcaneWeaponItem {
    public static final String SECOND = "arcane_judgement";

    public GodslayerItem(Properties properties) { super(() -> ModItems.TRANSCENDENT_MATRIX.get(), "godslayer", "annihilation", 50, 1.4f, 0, properties); }

    @Override public Component obstacle(ServerPlayer player, ItemStack stack) { return null; }
    /** See SupremeCasting. */
    @Override public void activate(ServerPlayer player, ItemStack stack, InteractionHand hand) {}
    @Override public Object[] abilityArgs() { return new Object[]{AAConfig.weapon("annihilation_damage"), AAConfig.weapon("annihilation_preparation_seconds")}; }
    @Override public Object[] passiveArgs() { return new Object[]{spellPowerText(), ActiveAbility.percent("godslayer_armor_penetration")}; }
    @Override public String keyHint() { return "key.supreme"; }

    public static MutableComponent secondName() { return Component.translatable("ability.ancientarcana." + SECOND); }
    public static MutableComponent secondDescription() { return Component.translatable("ability.ancientarcana." + SECOND + ".desc", AAConfig.weapon(SECOND + "_damage"), AAConfig.weapon(SECOND + "_preparation_seconds")); }
    public static MutableComponent secondCost() { return Component.translatable("ability.ancientarcana.cost.all", AAConfig.weapon(SECOND + "_mana"), AAConfig.weapon(SECOND + "_cooldown_seconds")); }
    public static MutableComponent fixed() { return Component.translatable("ability.ancientarcana.fixed"); }

    @Override
    public void describe(List<Component> tooltip) {
        tooltip.add(Component.translatable("item.ancientarcana.godslayer.title").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        tooltip.add(Component.translatable("item.ancientarcana.indestructible").withStyle(ChatFormatting.BLUE));
        tooltip.add(passive().withStyle(ChatFormatting.GRAY));
        ability(tooltip, abilityName(), abilityDescription(), abilityCost());
        ability(tooltip, secondName(), secondDescription(), secondCost());
        tooltip.add(fixed().withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable("ability.ancientarcana." + keyHint(), Component.keybind("key.ancientarcana.ability")).withStyle(ChatFormatting.DARK_GRAY));
    }

    private static void ability(List<Component> tooltip, MutableComponent name, MutableComponent description, MutableComponent cost) {
        tooltip.add(name.withStyle(ChatFormatting.YELLOW));
        tooltip.add(Component.literal(" ").append(description).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(" ").append(cost).withStyle(ChatFormatting.BLUE));
    }

    /** The game only asks things that wear out. */
    @Override public boolean isEnchantable(ItemStack stack) { return true; }
    @Override public boolean isFoil(ItemStack stack) { return stack.isEnchanted(); }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity target) {
        DarkWeaponItem.noteCharge(player, target);
        return false;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        DarkWeaponItem.forgetCharge(attacker);
        return super.hurtEnemy(stack, target, attacker);
    }
}
