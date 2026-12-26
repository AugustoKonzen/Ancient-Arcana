package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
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

    private ModAttributes() {}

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
        });
    }
}
