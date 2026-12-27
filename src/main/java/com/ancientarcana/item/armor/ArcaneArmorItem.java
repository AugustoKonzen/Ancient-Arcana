package com.ancientarcana.item.armor;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.registry.ModAttributes;
import com.ancientarcana.registry.ModItems;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Armor of the Arcane Beyond, which favours no school. What each piece and each full set gives is whatever the config has for it:
 * {@code <tier>_<bonus>_per_piece}, {@code <tier>_<piece>_<bonus>} and {@code <tier>_set_<bonus>}. Health, speed and Magic Resistance are
 * attributes of the piece; MagicStats and EndgameEvents read the rest.
 */
public final class ArcaneArmorItem extends ArmorItem {
    public static final String POWER = "spell_power", MANA = "max_mana", REGEN = "mana_regen", COOLDOWN = "cooldown_reduction", MAGIC = "magic_resistance", DAMAGE = "damage_reduction", FALL = "fall_damage_reduction",
            SPEED = "movement_speed", HEALTH = "max_health", HEALING = "healing_per_second", WARD = "ward";
    /** In the order of the tooltips. */
    private static final String[] BONUSES = {DAMAGE, MAGIC, HEALTH, MANA, POWER, REGEN, COOLDOWN, SPEED, FALL, HEALING, WARD};

    /** Each one starts from the piece of the one before. */
    public enum Tier implements ArmorMaterial {
        ARCANIUM(new int[]{4, 10, 7, 5}, 3.5f, 0.125f, 5, 18, () -> ModItems.ARCANIUM_INGOT.get(), ChatFormatting.AQUA),
        AETHERIUM(new int[]{5, 10, 8, 5}, 4, 0.15f, 12, 20, () -> ModItems.AETHERIUM_INGOT.get(), ChatFormatting.LIGHT_PURPLE),
        /** Never wears out. */
        TRANSCENDENT(new int[]{5, 11, 9, 5}, 5, 0.225f, 0, 25, () -> ModItems.TRANSCENDENT_MATRIX.get(), ChatFormatting.GOLD);

        private final int[] defense;
        private final float toughness, knockback;
        private final double overNetherite;
        private final int enchantability;
        private final Supplier<Item> repair;
        public final ChatFormatting color;

        /**
         * @param defense       helmet, chestplate, leggings and boots
         * @param overNetherite durability of each piece, as a multiple of that of the same piece of netherite. The only place where it is set.
         *                      It is high because the blows of the First Arcanist wear armor out by hundreds of points a minute.
         */
        Tier(int[] defense, float toughness, float knockback, double overNetherite, int enchantability, Supplier<Item> repair, ChatFormatting color) {
            this.defense = defense;
            this.toughness = toughness;
            this.knockback = knockback;
            this.overNetherite = overNetherite;
            this.enchantability = enchantability;
            this.repair = repair;
            this.color = color;
        }

        /** Name in the config, the texts and the textures. */
        public String id() { return name().toLowerCase(Locale.ROOT); }
        @Override public int getDurabilityForType(Type type) { return (int) Math.round(ArmorMaterials.NETHERITE.getDurabilityForType(type) * overNetherite); }
        @Override public int getDefenseForType(Type type) { return defense[type.ordinal()]; }
        @Override public int getEnchantmentValue() { return enchantability; }
        @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(repair.get()); }
        @Override public String getName() { return AncientArcana.MOD_ID + ":" + id(); }
        @Override public float getToughness() { return toughness; }
        @Override public float getKnockbackResistance() { return knockback; }

        /** What only the full set adds. */
        public double set(String bonus) { return AAConfig.armorOrZero(id() + "_set_" + bonus); }
        public MutableComponent setName() { return Component.translatable("armor.ancientarcana." + id() + ".set"); }
        public List<MutableComponent> setBonuses() {
            List<MutableComponent> lines = new ArrayList<>();
            for (String bonus : BONUSES) if (set(bonus) != 0) lines.add(describe(bonus, set(bonus)));
            if (this == TRANSCENDENT) lines.add(Component.translatable("armor.ancientarcana.arcane.flight"));
            return lines;
        }
    }

    private final Tier tier;
    private final UUID modifierId;

    public ArcaneArmorItem(Tier tier, Type type, Properties properties) {
        super(tier, type, properties);
        this.tier = tier;
        modifierId = UUID.nameUUIDFromBytes(("ancientarcana:" + tier.id() + "_armor/" + type.getName()).getBytes(StandardCharsets.UTF_8));
    }

    public Tier tier() { return tier; }

    // ------------------------------------------------------------------ what is worn

    public static boolean isFullSet(LivingEntity entity, Tier tier) {
        for (Type type : Type.values()) if (!(entity.getItemBySlot(type.getSlot()).getItem() instanceof ArcaneArmorItem piece) || piece.tier != tier || piece.getType() != type) return false;
        return true;
    }

    /** Sum of a bonus over everything worn, that of a full set included. */
    public static double worn(LivingEntity entity, String bonus) {
        double sum = 0;
        for (ItemStack stack : entity.getArmorSlots()) if (stack.getItem() instanceof ArcaneArmorItem piece) sum += piece.bonus(bonus);
        return sum + ofSet(entity, bonus);
    }

    /** The part of {@link #worn} that comes from a full set. */
    public static double ofSet(LivingEntity entity, String bonus) {
        return entity.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ArcaneArmorItem piece && isFullSet(entity, piece.tier) ? piece.tier.set(bonus) : 0;
    }

    /** What this piece alone gives. */
    public double bonus(String bonus) { return AAConfig.armorOrZero(tier.id() + "_" + bonus + "_per_piece") + AAConfig.armorOrZero(tier.id() + "_" + getType().getName() + "_" + bonus); }

    // ------------------------------------------------------------------ item

    /** Built on demand because the numbers come from the config, which changes with the world. */
    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        Multimap<Attribute, AttributeModifier> basic = super.getDefaultAttributeModifiers(slot);
        if (slot != getType().getSlot()) return basic;
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        builder.putAll(basic);
        builder.put(ModAttributes.MAGIC_RESISTANCE.get(), new AttributeModifier(modifierId, "Magic resistance", bonus(MAGIC), AttributeModifier.Operation.MULTIPLY_BASE));
        if (bonus(SPEED) != 0) builder.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(modifierId, "Arcane step", bonus(SPEED), AttributeModifier.Operation.MULTIPLY_BASE));
        if (bonus(HEALTH) != 0) builder.put(Attributes.MAX_HEALTH, new AttributeModifier(modifierId, "Ascendant life", bonus(HEALTH), AttributeModifier.Operation.ADDITION));
        return builder.build();
    }

    /** The game only asks things that wear out. */
    @Override public boolean isEnchantable(ItemStack stack) { return true; }

    // ------------------------------------------------------------------ descriptions, shared by the tooltip and the grimoire

    /** Leaves out what the game already lists as attributes. */
    public List<MutableComponent> bonuses() {
        List<MutableComponent> lines = new ArrayList<>();
        for (String bonus : BONUSES) if (bonus(bonus) != 0 && !bonus.equals(MAGIC) && !bonus.equals(SPEED) && !bonus.equals(HEALTH)) lines.add(describe(bonus, bonus(bonus)));
        return lines;
    }

    public static MutableComponent describe(String bonus, double value) {
        boolean plain = bonus.equals(MANA) || bonus.equals(HEALTH) || bonus.equals(HEALING) || bonus.equals(WARD);
        return Component.translatable("armor.ancientarcana.arcane." + bonus, plain ? number(value) : ElementalArmorItem.percent(value));
    }

    private static String number(double value) { return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value); }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        for (MutableComponent bonus : bonuses()) tooltip.add(bonus.withStyle(ChatFormatting.GRAY));
        if (tier == Tier.TRANSCENDENT) tooltip.add(Component.translatable("item.ancientarcana.indestructible").withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.translatable("armor.ancientarcana.elemental.set.tooltip", tier.setName()).withStyle(tier.color));
        for (MutableComponent bonus : tier.setBonuses()) tooltip.add(Component.literal(" ").append(bonus).withStyle(ChatFormatting.GRAY));
    }
}
