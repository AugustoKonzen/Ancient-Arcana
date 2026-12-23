package com.ancientarcana.item.armor;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.registry.ModAttributes;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * Piece of the Elemental Armor. Resistance and speed are attributes of the piece; the magical bonuses, those of the full
 * set included, are read by MagicStats, and the softer fall by CombatEvents.
 */
public final class ElementalArmorItem extends ArmorItem {
    private static final String TEXT = "armor.ancientarcana.elemental.";
    private final UUID modifierId;

    public ElementalArmorItem(Type type, Properties properties) {
        super(ElementalArmorMaterial.INSTANCE, type, properties);
        modifierId = UUID.nameUUIDFromBytes(("ancientarcana:elemental_armor/" + type.getName()).getBytes(StandardCharsets.UTF_8));
    }

    // ------------------------------------------------------------------ what is worn

    public static boolean isWearing(LivingEntity entity, Type type) {
        return entity.getItemBySlot(type.getSlot()).getItem() instanceof ElementalArmorItem piece && piece.getType() == type;
    }

    /** Whether Elemental Attunement is active. */
    public static boolean isFullSet(LivingEntity entity) {
        for (Type type : Type.values()) if (!isWearing(entity, type)) return false;
        return true;
    }

    // ------------------------------------------------------------------ attributes

    /** Elemental Resistance of this piece alone, Elemental Barrier included. */
    public double resistance() {
        double shared = AAConfig.armorValue("elemental_resistance_per_piece");
        return getType() == Type.CHESTPLATE ? shared + AAConfig.armorValue("chestplate_elemental_resistance") : shared;
    }

    /** Built on demand because the numbers come from the config, which changes with the world. */
    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        Multimap<Attribute, AttributeModifier> basic = super.getDefaultAttributeModifiers(slot);
        if (slot != getType().getSlot()) return basic;
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        builder.putAll(basic);
        builder.put(ModAttributes.ELEMENTAL_RESISTANCE.get(), new AttributeModifier(modifierId, "Elemental resistance", resistance(), AttributeModifier.Operation.MULTIPLY_BASE));
        if (getType() == Type.BOOTS) {
            builder.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(modifierId, "Elemental Agility", AAConfig.armorValue("boots_movement_speed"), AttributeModifier.Operation.MULTIPLY_BASE));
        }
        return builder.build();
    }

    // ------------------------------------------------------------------ descriptions, shared by the tooltip and the grimoire

    public MutableComponent bonusName() { return Component.translatable(TEXT + getType().getName()); }

    public MutableComponent bonusDescription() {
        Object[] numbers = switch (getType()) {
            case HELMET -> new Object[]{percent("helmet_elemental_power")};
            case CHESTPLATE -> new Object[]{percent("chestplate_elemental_resistance")};
            case LEGGINGS -> new Object[]{number(AAConfig.armorValue("leggings_max_mana"))};
            case BOOTS -> new Object[]{percent("boots_movement_speed"), percent("boots_fall_damage_reduction")};
        };
        return Component.translatable(TEXT + getType().getName() + ".desc", numbers);
    }

    public static MutableComponent setName() { return Component.translatable(TEXT + "set"); }

    public static List<MutableComponent> setBonuses() {
        return List.of(Component.translatable(TEXT + "set.power", percent("set_elemental_power")),
                Component.translatable(TEXT + "set.regen", percent("set_mana_regen")),
                Component.translatable(TEXT + "set.cooldown", percent("set_cooldown_recovery")));
    }

    /** A bonus from the config as a percentage. */
    public static String percent(String name) { return percent(AAConfig.armorValue(name)); }

    public static String percent(double fraction) { return number(Math.round(fraction * 1000) / 10.0) + "%"; }

    private static String number(double value) { return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value); }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(bonusName().withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal(" ").append(bonusDescription()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(TEXT + "set.tooltip", setName()).withStyle(ChatFormatting.GOLD));
        for (MutableComponent bonus : setBonuses()) tooltip.add(Component.literal(" ").append(bonus).withStyle(ChatFormatting.GRAY));
    }
}
