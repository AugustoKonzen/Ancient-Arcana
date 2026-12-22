package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.enchantment.ArcaneEnchantment;
import com.ancientarcana.enchantment.PowerEnchantment;
import com.ancientarcana.item.AncientSpellGloveItem;
import com.ancientarcana.spell.Element;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

/** Registry names double as the config keys of the per-level bonus. */
public final class ModEnchantments {
    public static final DeferredRegister<Enchantment> ENCHANTMENTS = DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, AncientArcana.MOD_ID);
    public static final EnchantmentCategory SPELL_GLOVE = EnchantmentCategory.create("ANCIENTARCANA_SPELL_GLOVE", item -> item instanceof AncientSpellGloveItem);
    public static final EnchantmentCategory MELEE_WEAPON = EnchantmentCategory.create("ANCIENTARCANA_MELEE_WEAPON", item -> item instanceof SwordItem || item instanceof AxeItem);

    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Map<Element, RegistryObject<Enchantment>> ELEMENT_POWER = new EnumMap<>(Element.class);

    public static final RegistryObject<Enchantment> MANA_REGEN = armor("mana_regen", 3);
    public static final RegistryObject<Enchantment> MAX_MANA = armor("max_mana", 5);
    public static final RegistryObject<Enchantment> ELEMENTAL_POWER = power("elemental_power", 5);
    public static final RegistryObject<Enchantment> ANCIENT_POWER = ENCHANTMENTS.register("ancient_power",
            () -> new ArcaneEnchantment(Enchantment.Rarity.RARE, SPELL_GLOVE, new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}, 3));
    public static final RegistryObject<Enchantment> COOLDOWN_REDUCTION = armor("cooldown_reduction", 3);
    public static final RegistryObject<Enchantment> DECAPITATION = ENCHANTMENTS.register("decapitation",
            () -> new ArcaneEnchantment(Enchantment.Rarity.RARE, MELEE_WEAPON, new EquipmentSlot[]{EquipmentSlot.MAINHAND}, 3));

    static {
        ELEMENT_POWER.put(Element.FIRE, power("fire_power", 5));
        ELEMENT_POWER.put(Element.EARTH, power("earth_power", 5));
        ELEMENT_POWER.put(Element.WIND, power("air_power", 5));
        ELEMENT_POWER.put(Element.LIGHTNING, power("electric_power", 5));
        ELEMENT_POWER.put(Element.ICE, power("ice_power", 5));
        ELEMENT_POWER.put(Element.LIGHT, power("light_power", 3));
        ELEMENT_POWER.put(Element.DARKNESS, power("darkness_power", 3));
    }

    private ModEnchantments() {}

    public static RegistryObject<Enchantment> powerFor(Element element) {
        return ELEMENT_POWER.get(element);
    }

    private static RegistryObject<Enchantment> armor(String name, int maxLevel) {
        return ENCHANTMENTS.register(name, () -> new ArcaneEnchantment(Enchantment.Rarity.UNCOMMON, EnchantmentCategory.ARMOR, ARMOR, maxLevel));
    }

    private static RegistryObject<Enchantment> power(String name, int maxLevel) {
        return ENCHANTMENTS.register(name, () -> new PowerEnchantment(ARMOR, maxLevel));
    }
}
