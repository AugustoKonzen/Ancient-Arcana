package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.item.armor.ArcaneArmorItem;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModAttributes {
    public static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(ForgeRegistries.ATTRIBUTES, AncientArcana.MOD_ID);

    /**
     * Protection against the damage types tagged as elemental, whoever deals them. Every living entity has it, so equipment,
     * effects and creatures may all change it. 1 is no resistance and each 0.01 above it is 1%, so that a MULTIPLY_BASE
     * modifier of 0.05 adds 5% and is also described that way in tooltips. The maximum keeps anyone from becoming immune.
     */
    public static final RegistryObject<Attribute> ELEMENTAL_RESISTANCE = ATTRIBUTES.register("elemental_resistance",
            () -> new RangedAttribute("attribute.name.ancientarcana.elemental_resistance", 1, 0, 1.8).setSyncable(true));

    /** The same, against the damage types tagged as light. */
    public static final RegistryObject<Attribute> LIGHT_RESISTANCE = ATTRIBUTES.register("light_resistance",
            () -> new RangedAttribute("attribute.name.ancientarcana.light_resistance", 1, 0, 1.8).setSyncable(true));

    /** The same, against the damage types tagged as darkness. */
    public static final RegistryObject<Attribute> DARKNESS_RESISTANCE = ATTRIBUTES.register("darkness_resistance",
            () -> new RangedAttribute("attribute.name.ancientarcana.darkness_resistance", 1, 0, 1.8).setSyncable(true));

    /** The same, against all of them and against arcane damage. It adds up with the one of the school. */
    public static final RegistryObject<Attribute> MAGIC_RESISTANCE = ATTRIBUTES.register("magic_resistance",
            () -> new RangedAttribute("attribute.name.ancientarcana.magic_resistance", 1, 0, 1.8).setSyncable(true));
    /** No sum of resistances goes further, as with each one alone. */
    private static final double MOST = 0.8;

    private ModAttributes() {}

    /** Fraction of the damage that is ignored; only its type matters, never who caused it. Zero for what is not magic. */
    public static double resistance(LivingEntity entity, DamageSource source) {
        double school;
        if (source.is(ModTags.ELEMENTAL_DAMAGE)) school = elementalResistance(entity);
        else if (source.is(ModTags.LIGHT_DAMAGE)) school = lightResistance(entity);
        else if (source.is(ModTags.DARKNESS_DAMAGE)) school = darknessResistance(entity);
        else if (source.is(ModTags.ARCANE_DAMAGE)) school = 0;
        else return 0;
        return Math.min(MOST, school + magicResistance(entity));
    }

    /** That of the pieces, which is an attribute, and that of a full set. */
    public static double magicResistance(LivingEntity entity) { return resistance(entity, MAGIC_RESISTANCE.get()) + ArcaneArmorItem.ofSet(entity, ArcaneArmorItem.MAGIC); }

    /** Fraction of elemental damage that is ignored; negative for the vulnerable. */
    public static double elementalResistance(LivingEntity entity) { return resistance(entity, ELEMENTAL_RESISTANCE.get()); }
    public static double lightResistance(LivingEntity entity) { return resistance(entity, LIGHT_RESISTANCE.get()); }
    public static double darknessResistance(LivingEntity entity) { return resistance(entity, DARKNESS_RESISTANCE.get()); }

    private static double resistance(LivingEntity entity, Attribute type) {
        AttributeInstance attribute = entity.getAttribute(type);
        return attribute == null ? 0 : attribute.getValue() - 1;
    }

    @SubscribeEvent
    public static void attach(EntityAttributeModificationEvent event) {
        event.getTypes().forEach(type -> {
            event.add(type, ELEMENTAL_RESISTANCE.get());
            event.add(type, LIGHT_RESISTANCE.get());
            event.add(type, DARKNESS_RESISTANCE.get());
            event.add(type, MAGIC_RESISTANCE.get());
        });
    }
}
