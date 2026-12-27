package com.ancientarcana.client;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.client.model.ArcanistModel;
import com.ancientarcana.client.model.CitadelModel;
import com.ancientarcana.client.model.ConstructModel;
import com.ancientarcana.client.model.CryptModel;
import com.ancientarcana.client.model.SanctuaryModel;
import com.ancientarcana.client.model.SpiritModel;
import com.ancientarcana.client.model.WispModel;
import com.ancientarcana.client.particle.ArcaneParticle;
import com.ancientarcana.client.render.*;
import com.ancientarcana.entity.DarkBolt;
import com.ancientarcana.entity.LightBolt;
import com.ancientarcana.item.AncientThomeItem;
import com.ancientarcana.registry.BeyondBlocks;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.registry.ModParticles;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.HangingSignRenderer;
import net.minecraft.client.renderer.blockentity.SignRenderer;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private static final String CATEGORY = "key.categories.ancientarcana";
    public static final KeyMapping SPELL_MENU = new KeyMapping("key.ancientarcana.spell_menu", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);
    public static final KeyMapping CAST = new KeyMapping("key.ancientarcana.cast", KeyConflictContext.IN_GAME,
            InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_RIGHT, CATEGORY);
    public static final KeyMapping ABILITY = new KeyMapping("key.ancientarcana.ability", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
    /** One for each Quick Cast slot. Which spell each one casts belongs to the character; which key it is, to the player's controls. */
    public static final KeyMapping[] QUICK_CAST = {quickCast(1, GLFW.GLFW_KEY_Z), quickCast(2, GLFW.GLFW_KEY_X), quickCast(3, GLFW.GLFW_KEY_C)};

    private ClientSetup() {}

    private static KeyMapping quickCast(int number, int key) {
        return new KeyMapping("key.ancientarcana.quick_cast_" + number, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, key, CATEGORY);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(SPELL_MENU);
        event.register(CAST);
        event.register(ABILITY);
        for (KeyMapping key : QUICK_CAST) event.register(key);
    }

    @SubscribeEvent
    public static void properties(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(ModItems.AEGIS_OF_DAWN.get(), ResourceLocation.withDefaultNamespace("blocking"),
                (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1 : 0));
    }

    @SubscribeEvent
    public static void sky(RegisterDimensionSpecialEffectsEvent event) { event.register(AncientArcana.id("arcane_beyond"), new BeyondSky()); }

    @SubscribeEvent
    public static void woods(FMLClientSetupEvent event) { event.enqueueWork(() -> Sheets.addWoodType(BeyondBlocks.ASTRAL)); }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("magic", new MagicHud());
        event.registerAboveAll("projection", GhostStructure::renderHud);
        event.registerBelowAll("rift", RiftSight::render);
        event.registerAboveAll("flash", ClientSenses::renderFlash);
    }

    @SubscribeEvent
    public static void itemColors(RegisterColorHandlersEvent.Item event) {
        event.register(AncientThomeItem::color, ModItems.ANCIENT_UNORTHODOX_THOME.get());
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
        event.registerEntityRenderer(ModEntities.FISH.get(), c -> new ThrownItemRenderer<>(c, 1.6f, false));
        event.registerEntityRenderer(ModEntities.PANIC_CREEPER.get(), CreeperRenderer::new);
        ModEntities.WISPS.values().forEach(type -> event.registerEntityRenderer(type.get(), WispRenderer::new));
        event.registerEntityRenderer(ModEntities.ELEMENTAL_BOLT.get(), ElementalBoltRenderer::new);
        event.registerEntityRenderer(ModEntities.GUARDIAN.get(), c -> new ConstructRenderer<>(c, ConstructModel.GUARDIAN, 1, 0.5f));
        event.registerEntityRenderer(ModEntities.GOLEM.get(), c -> new ConstructRenderer<>(c, ConstructModel.GOLEM, 1.1f, 0.9f));
        event.registerEntityRenderer(ModEntities.PRIMORDIAL.get(), c -> new ConstructRenderer<>(c, ConstructModel.PRIMORDIAL, 1.6f, 1.4f));
        event.registerEntityRenderer(ModEntities.LIGHT_BOLT.get(), c -> new OrbRenderer<>(c, "light_bolt", LightBolt::isLance));
        event.registerEntityRenderer(ModEntities.RADIANT_SPIRIT.get(), SpiritRenderer::new);
        event.registerEntityRenderer(ModEntities.FALLEN_GUARDIAN.get(), c -> new SanctuaryMobRenderer<>(c, SanctuaryModel.GUARDIAN, 1, 0.5f));
        event.registerEntityRenderer(ModEntities.CATHEDRAL_SENTINEL.get(), c -> new SanctuaryMobRenderer<>(c, SanctuaryModel.SENTINEL, 1.05f, 0.8f));
        event.registerEntityRenderer(ModEntities.LOST_ACOLYTE.get(), c -> new SanctuaryMobRenderer<>(c, SanctuaryModel.ACOLYTE, 1, 0.5f));
        event.registerEntityRenderer(ModEntities.FALLEN_ARCHANGEL.get(), c -> new SanctuaryMobRenderer<>(c, SanctuaryModel.ARCHANGEL, 1.35f, 0.8f));
        event.registerEntityRenderer(ModEntities.DARK_BOLT.get(), c -> new OrbRenderer<>(c, "dark_bolt", DarkBolt::isLarge));
        event.registerEntityRenderer(ModEntities.RESTLESS_SOUL.get(), c -> new CryptMobRenderer<>(c, CryptModel.SOUL, 1, 0.3f));
        event.registerEntityRenderer(ModEntities.CRYPT_KNIGHT.get(), c -> new CryptMobRenderer<>(c, CryptModel.KNIGHT, 1, 0.5f));
        event.registerEntityRenderer(ModEntities.SPECTRAL_WARRIOR.get(), c -> new CryptMobRenderer<>(c, CryptModel.KNIGHT, 0.95f, 0.3f));
        event.registerEntityRenderer(ModEntities.GRAVE_STALKER.get(), c -> new CryptMobRenderer<>(c, CryptModel.STALKER, 1, 0.5f));
        event.registerEntityRenderer(ModEntities.BONE_COLOSSUS.get(), c -> new CryptMobRenderer<>(c, CryptModel.COLOSSUS, 1.15f, 0.9f));
        event.registerEntityRenderer(ModEntities.ANCIENT_LICH.get(), c -> new CryptMobRenderer<>(c, CryptModel.LICH, 1.2f, 0.7f));
        event.registerEntityRenderer(ModEntities.ARCANE_BOLT.get(), ArcaneBoltRenderer::new);
        event.registerEntityRenderer(ModEntities.ANNIHILATION_WAVE.get(), AnnihilationWaveRenderer::new);
        event.registerEntityRenderer(ModEntities.RIFT_WRAITH.get(), c -> new CitadelMobRenderer<>(c, CitadelModel.WRAITH, 1, 0.3f));
        event.registerEntityRenderer(ModEntities.ASTRAL_SENTINEL.get(), c -> new CitadelMobRenderer<>(c, CitadelModel.SENTINEL, 1.02f, 0.6f));
        event.registerEntityRenderer(ModEntities.CONVERGENCE_MAGE.get(), c -> new CitadelMobRenderer<>(c, CitadelModel.MAGE, 1, 0.5f));
        event.registerEntityRenderer(ModEntities.ARCANE_COLOSSUS.get(), c -> new CitadelMobRenderer<>(c, CitadelModel.COLOSSUS, 1.25f, 1.2f));
        event.registerEntityRenderer(ModEntities.ARCANE_ECHO.get(), CitadelMobRenderer.Echo::new);
        event.registerEntityRenderer(ModEntities.FIRST_ARCANIST.get(), ArcanistRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.SCRIPTORIUM_ENTITY.get(), ScriptoriumRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.SARCOPHAGUS_ENTITY.get(), SarcophagusRenderer::new);
        event.registerBlockEntityRenderer(BeyondBlocks.ALTAR_ENTITY.get(), ConvergenceAltarRenderer::new);
        event.registerBlockEntityRenderer(BeyondBlocks.PEDESTAL_ENTITY.get(), CorePedestalRenderer::new);
        event.registerBlockEntityRenderer(BeyondBlocks.SIGN_ENTITY.get(), SignRenderer::new);
        event.registerBlockEntityRenderer(BeyondBlocks.HANGING_SIGN_ENTITY.get(), HangingSignRenderer::new);
        event.registerEntityRenderer(ModEntities.ASTRAL_BOAT.get(), c -> new AstralBoatRenderer(c, false));
        event.registerEntityRenderer(ModEntities.ASTRAL_CHEST_BOAT.get(), c -> new AstralBoatRenderer(c, true));
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(WispModel.LAYER, WispModel::create);
        event.registerLayerDefinition(ConstructModel.GUARDIAN, ConstructModel::guardian);
        event.registerLayerDefinition(ConstructModel.GOLEM, ConstructModel::golem);
        event.registerLayerDefinition(ConstructModel.PRIMORDIAL, ConstructModel::primordial);
        event.registerLayerDefinition(SpiritModel.LAYER, SpiritModel::create);
        event.registerLayerDefinition(SanctuaryModel.GUARDIAN, SanctuaryModel::guardian);
        event.registerLayerDefinition(SanctuaryModel.SENTINEL, SanctuaryModel::sentinel);
        event.registerLayerDefinition(SanctuaryModel.ACOLYTE, SanctuaryModel::acolyte);
        event.registerLayerDefinition(SanctuaryModel.ARCHANGEL, SanctuaryModel::archangel);
        event.registerLayerDefinition(CryptModel.SOUL, CryptModel::soul);
        event.registerLayerDefinition(CryptModel.KNIGHT, CryptModel::knight);
        event.registerLayerDefinition(CryptModel.STALKER, CryptModel::stalker);
        event.registerLayerDefinition(CryptModel.COLOSSUS, CryptModel::colossus);
        event.registerLayerDefinition(CryptModel.LICH, CryptModel::lich);
        event.registerLayerDefinition(CitadelModel.WRAITH, CitadelModel::wraith);
        event.registerLayerDefinition(CitadelModel.SENTINEL, CitadelModel::sentinel);
        event.registerLayerDefinition(CitadelModel.MAGE, CitadelModel::mage);
        event.registerLayerDefinition(CitadelModel.COLOSSUS, CitadelModel::colossus);
        event.registerLayerDefinition(ArcanistModel.LAYER, ArcanistModel::create);
    }

    @SubscribeEvent
    public static void models(ModelEvent.RegisterAdditional event) {
        event.register(ScriptoriumRenderer.BOOK);
        event.register(SarcophagusRenderer.FUNERARY);
        event.register(SarcophagusRenderer.ANCIENT);
    }
}
