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

import static com.ancientarcana.item.armor.ElementalArmorItem.percent;

/** Piece of the Seraphic Armor: for Light what {@link ElementalArmorItem} is for the elements, and read in the same places. */
public final class SeraphicArmorItem extends ArmorItem {
    private static final String TEXT = "armor.ancientarcana.seraphic.";
    private final UUID modifierId;

    public SeraphicArmorItem(Type type, Properties properties) {
        super(SeraphicArmorMaterial.INSTANCE, type, properties);
        modifierId = UUID.nameUUIDFromBytes(("ancientarcana:seraphic_armor/" + type.getName()).getBytes(StandardCharsets.UTF_8));
    }

    public static boolean isWearing(LivingEntity entity, Type type) {
        return entity.getItemBySlot(type.getSlot()).getItem() instanceof SeraphicArmorItem piece && piece.getType() == type;
    }

    /** Whether Divine Attunement is active. */
    public static boolean isFullSet(LivingEntity entity) {
        for (Type type : Type.values()) if (!isWearing(entity, type)) return false;
        return true;
    }

    /** Light Resistance of this piece alone. */
    public double resistance() {
        double shared = AAConfig.armorValue("seraphic_light_resistance_per_piece");
        return getType() == Type.CHESTPLATE ? shared + AAConfig.armorValue("seraphic_chestplate_light_resistance") : shared;
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        Multimap<Attribute, AttributeModifier> basic = super.getDefaultAttributeModifiers(slot);
        if (slot != getType().getSlot()) return basic;
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        builder.putAll(basic);
        builder.put(ModAttributes.LIGHT_RESISTANCE.get(), new AttributeModifier(modifierId, "Light resistance", resistance(), AttributeModifier.Operation.MULTIPLY_BASE));
        if (getType() == Type.BOOTS) {
            builder.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(modifierId, "Seraphic step", AAConfig.armorValue("seraphic_boots_movement_speed"), AttributeModifier.Operation.MULTIPLY_BASE));
        }
        return builder.build();
    }

    // ------------------------------------------------------------------ descriptions, shared by the tooltip and the grimoire

    public MutableComponent bonusName() { return Component.translatable(TEXT + getType().getName()); }

    public MutableComponent bonusDescription() {
        Object[] numbers = switch (getType()) {
            case HELMET -> new Object[]{percent("seraphic_helmet_light_power")};
            case CHESTPLATE -> new Object[]{percent("seraphic_chestplate_light_resistance")};
            case LEGGINGS -> new Object[]{number(AAConfig.armorValue("seraphic_leggings_max_mana"))};
            case BOOTS -> new Object[]{percent("seraphic_boots_movement_speed"), percent("seraphic_boots_fall_damage_reduction")};
        };
        return Component.translatable(TEXT + getType().getName() + ".desc", numbers);
    }

    public static MutableComponent setName() { return Component.translatable(TEXT + "set"); }

    public static List<MutableComponent> setBonuses() {
        return List.of(Component.translatable(TEXT + "set.power", percent("seraphic_set_light_power")),
                Component.translatable(TEXT + "set.regen", percent("seraphic_set_mana_regen")),
                Component.translatable(TEXT + "set.cooldown", percent("seraphic_set_cooldown_recovery")));
    }

    private static String number(double value) { return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value); }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(bonusName().withStyle(ChatFormatting.YELLOW));
        tooltip.add(Component.literal(" ").append(bonusDescription()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("armor.ancientarcana.elemental.set.tooltip", setName()).withStyle(ChatFormatting.GOLD));
        for (MutableComponent bonus : setBonuses()) tooltip.add(Component.literal(" ").append(bonus).withStyle(ChatFormatting.GRAY));
    }
}
