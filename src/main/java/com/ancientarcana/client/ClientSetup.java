package com.ancientarcana.client;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.client.particle.ArcaneParticle;
import com.ancientarcana.client.render.*;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModParticles;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private static final String CATEGORY = "key.categories.ancientarcana";
    public static final KeyMapping SPELL_MENU = new KeyMapping("key.ancientarcana.spell_menu", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);
    public static final KeyMapping CAST = new KeyMapping("key.ancientarcana.cast", KeyConflictContext.IN_GAME,
            InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_RIGHT, CATEGORY);

    private ClientSetup() {}

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(SPELL_MENU);
        event.register(CAST);
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("magic", new MagicHud());
    }

    @SubscribeEvent
    public static void particles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.GLYPH.get(), ArcaneParticle.Glyph::new);
        event.registerSpriteSet(ModParticles.BEAM.get(), ArcaneParticle.Beam::new);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.FIREBALL.get(), c -> new SpellProjectileRenderer<>(c, "fireball", 0.9f));
        event.registerEntityRenderer(ModEntities.FROSTBOLT.get(), c -> new SpellProjectileRenderer<>(c, "frostbolt", 0.7f));
        event.registerEntityRenderer(ModEntities.SPELL_VISUAL.get(), SpellVisualRenderer::new);
        event.registerEntityRenderer(ModEntities.RAISED_SKELETON.get(), SkeletonRenderer::new);
        event.registerEntityRenderer(ModEntities.RAISED_ZOMBIE.get(), ZombieRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.SCRIPTORIUM_ENTITY.get(), ScriptoriumRenderer::new);
    }

    @SubscribeEvent
    public static void models(ModelEvent.RegisterAdditional event) {
        event.register(ScriptoriumRenderer.BOOK);
    }
}
