package com.ancientarcana.item.armor;

import com.ancientarcana.config.AAConfig;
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
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import static com.ancientarcana.item.armor.ElementalArmorItem.percent;

/** Armor of a single school: for it what {@link ElementalArmorItem} is for the elements, and read in the same places. */
public abstract class AttunedArmorItem extends ArmorItem {
    private final String set, school;
    private final Supplier<Attribute> resisted;
    private final ChatFormatting color;
    private final UUID modifierId;

    /** @param set name of the set, and @param school that of the school, in the config and in the texts */
    protected AttunedArmorItem(ArmorMaterial material, String set, String school, Supplier<Attribute> resisted, ChatFormatting color, Type type, Properties properties) {
        super(material, type, properties);
        this.set = set;
        this.school = school;
        this.resisted = resisted;
        this.color = color;
        modifierId = UUID.nameUUIDFromBytes(("ancientarcana:" + set + "_armor/" + type.getName()).getBytes(StandardCharsets.UTF_8));
    }

    static boolean isWearing(LivingEntity entity, Type type, Class<? extends AttunedArmorItem> armor) {
        return entity.getItemBySlot(type.getSlot()).getItem() instanceof ArmorItem piece && armor.isInstance(piece) && piece.getType() == type;
    }

    static boolean isFullSet(LivingEntity entity, Class<? extends AttunedArmorItem> armor) {
        for (Type type : Type.values()) if (!isWearing(entity, type, armor)) return false;
        return true;
    }

    public final String set() { return set; }
    /** Name of the resistance it gives, as in its attribute. */
    public final String resisted() { return school + "_resistance"; }
    /** Power of the helmet and of the full set together. */
    public final double totalPower() { return value("helmet_" + school + "_power") + value("set_" + school + "_power"); }

    /** A number of this armor in the config. */
    public final double value(String name) { return AAConfig.armorValue(set + "_" + name); }

    /** Resistance of this piece alone. */
    public final double resistance() {
        double shared = value(school + "_resistance_per_piece");
        return getType() == Type.CHESTPLATE ? shared + value("chestplate_" + school + "_resistance") : shared;
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        Multimap<Attribute, AttributeModifier> basic = super.getDefaultAttributeModifiers(slot);
        if (slot != getType().getSlot()) return basic;
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        builder.putAll(basic);
        builder.put(resisted.get(), new AttributeModifier(modifierId, "Attuned resistance", resistance(), AttributeModifier.Operation.MULTIPLY_BASE));
        if (getType() == Type.BOOTS) builder.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(modifierId, "Attuned step", value("boots_movement_speed"), AttributeModifier.Operation.MULTIPLY_BASE));
        return builder.build();
    }

    // ------------------------------------------------------------------ descriptions, shared by the tooltip and the grimoire

    private MutableComponent text(String key, Object... numbers) { return Component.translatable("armor.ancientarcana." + set + "." + key, numbers); }

    public final MutableComponent bonusName() { return text(getType().getName()); }

    public final MutableComponent bonusDescription() {
        Object[] numbers = switch (getType()) {
            case HELMET -> new Object[]{percent(value("helmet_" + school + "_power"))};
            case CHESTPLATE -> new Object[]{percent(value("chestplate_" + school + "_resistance"))};
            case LEGGINGS -> new Object[]{number(value("leggings_max_mana"))};
            case BOOTS -> new Object[]{percent(value("boots_movement_speed")), percent(value("boots_fall_damage_reduction"))};
        };
        return text(getType().getName() + ".desc", numbers);
    }

    public final MutableComponent setName() { return text("set"); }

    public final List<MutableComponent> setBonuses() {
        return List.of(text("set.power", percent(value("set_" + school + "_power"))), text("set.regen", percent(value("set_mana_regen"))), text("set.cooldown", percent(value("set_cooldown_recovery"))));
    }

    private static String number(double value) { return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value); }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(bonusName().withStyle(color));
        tooltip.add(Component.literal(" ").append(bonusDescription()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("armor.ancientarcana.elemental.set.tooltip", setName()).withStyle(ChatFormatting.GOLD));
        for (MutableComponent bonus : setBonuses()) tooltip.add(Component.literal(" ").append(bonus).withStyle(ChatFormatting.GRAY));
    }
}
