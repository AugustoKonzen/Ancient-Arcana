package com.ancientarcana;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.network.Network;
import com.ancientarcana.registry.*;
import com.ancientarcana.spell.Spells;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(AncientArcana.MOD_ID)
public final class AncientArcana {
    public static final String MOD_ID = "ancientarcana";

    public AncientArcana(FMLJavaModLoadingContext context) {
        IEventBus modBus = context.getModEventBus();

        // Spells must be defined before the config, which is generated from their definitions.
        Spells.bootstrap();
        context.registerConfig(ModConfig.Type.SERVER, AAConfig.buildSpec());

        ModBlocks.BLOCKS.register(modBus);
        ModBlocks.BLOCK_ENTITIES.register(modBus);
        ModAttributes.ATTRIBUTES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModItems.TABS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        ModEffects.EFFECTS.register(modBus);
        ModEnchantments.ENCHANTMENTS.register(modBus);
        ModParticles.PARTICLES.register(modBus);
        ModWorldgen.DENSITY.register(modBus);
        ModWorldgen.FEATURES.register(modBus);
        ModStructures.TYPES.register(modBus);
        ModStructures.PIECES.register(modBus);
        ModRecipes.SERIALIZERS.register(modBus);
        Network.register();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
