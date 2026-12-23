package com.ancientarcana.item.weapon;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.config.AAConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

/** Item with an ability that costs mana; {@link WeaponAbilities} pays for it. */
public interface ActiveAbility {
    /** Name of the ability in the config and in the texts. */
    String ability();

    /** Why it cannot be used right now, or null. Nothing is spent then. */
    @Nullable Component obstacle(ServerPlayer player, ItemStack stack);

    /** Only called when there is no obstacle and the mana is there. */
    void activate(ServerPlayer player, ItemStack stack, InteractionHand hand);

    /** Numbers of the description of the ability, and of the passive effect. */
    Object[] abilityArgs();
    Object[] passiveArgs();

    default ResourceLocation abilityId() { return AncientArcana.id("ability/" + ability()); }
    default double mana() { return AAConfig.weaponValue(ability() + "_mana"); }
    default int cooldownTicks() { return (int) Math.round(AAConfig.weaponValue(ability() + "_cooldown_seconds") * 20); }

    default MutableComponent abilityName() { return Component.translatable("ability.ancientarcana." + ability()); }
    default MutableComponent abilityDescription() { return Component.translatable("ability.ancientarcana." + ability() + ".desc", abilityArgs()); }
    default MutableComponent abilityCost() {
        return Component.translatable("ability.ancientarcana.cost", AAConfig.weapon(ability() + "_mana"), AAConfig.weapon(ability() + "_cooldown_seconds"));
    }
    default MutableComponent passive() { return Component.translatable("ability.ancientarcana." + ability() + ".passive", passiveArgs()); }

    default void describe(List<Component> tooltip) {
        tooltip.add(passive().withStyle(ChatFormatting.GRAY));
        tooltip.add(abilityName().withStyle(ChatFormatting.YELLOW));
        tooltip.add(Component.literal(" ").append(abilityDescription()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(" ").append(abilityCost()).withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.literal(" ").append(Component.translatable("ability.ancientarcana." + keyHint(), Component.keybind("key.ancientarcana.ability"))).withStyle(ChatFormatting.DARK_GRAY));
    }

    /** How to use it. */
    default String keyHint() { return "key"; }

    /** A fraction of the config as a percentage. */
    static String percent(String name) {
        double value = Math.round(AAConfig.weaponOrDefault(name) * 1000) / 10.0;
        return (value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value)) + "%";
    }
}
