package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.SpellVisual;
import com.ancientarcana.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;

public final class SpellVisualRenderer extends EntityRenderer<SpellVisual> {
    private static final ResourceLocation CIRCLE = AncientArcana.id("textures/entity/summoning_circle.png");
    private static final ResourceLocation HALO = AncientArcana.id("textures/entity/radiant_circle.png");
    private static final ResourceLocation RIFT = AncientArcana.id("textures/entity/soul_circle.png");
    private static final ResourceLocation HAND = AncientArcana.id("textures/entity/spectral_hand.png");
    private static final ResourceLocation ARCANE = AncientArcana.id("textures/entity/arcane_circle.png"), LANE = AncientArcana.id("textures/entity/arcane_lane.png"), WAVE = AncientArcana.id("textures/entity/arcane_wave.png");
    private static final int[] SCHOOLS = {0xFF9A4A, 0xFFE9A0, 0xB070FF};
    private static final int HANDS = 16, SIDES = 48;
    private static final float[] LIGHT = {1, 0.88f, 0.5f};
    private static final BlockState SPIKE = Blocks.POINTED_DRIPSTONE.defaultBlockState();
    private final BlockRenderDispatcher blocks;
    private final ItemRenderer items;
    private final ItemStack godslayer = new ItemStack(ModItems.GODSLAYER.get());

    public SpellVisualRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockRenderDispatcher();
        items = context.getItemRenderer();
    }

    @Override
    public void render(SpellVisual entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = entity.tickCount + partialTick;
        float left = entity.lifetime() - age;
        float width = entity.visualWidth(), height = entity.visualHeight();
        pose.pushPose();
        switch (entity.kind()) {
            case SPIKE -> {
                // Bursts out in 3 ticks and sinks back in the last 6.
                float shown = Mth.clamp(Math.min(age / 3, left / 6), 0, 1);
                pose.translate(0, (shown - 1) * height, 0);
                pose.mulPose(Axis.YP.rotationDegrees(entity.getYRot()));
                float half = height / 2;
                spikePart(pose, buffers, light, width, half, 0, DripstoneThickness.FRUSTUM);
                spikePart(pose, buffers, light, width, half, half, DripstoneThickness.TIP);
            }
            case ICE -> {
                pose.scale(width, height, width);
                pose.translate(-0.5, 0, -0.5);
                blocks.renderSingleBlock(Blocks.ICE.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            }
            case CIRCLE, HALO, RIFT -> {
                float shown = Mth.clamp(Math.min(age / 8, left / 8), 0, 1);
                pose.translate(0, 0.03, 0);
                pose.mulPose(Axis.YP.rotationDegrees(age * 4));
                pose.mulPose(Axis.XP.rotationDegrees(-90));
                pose.scale(width * shown, width * shown, 1);
                Quads.square(pose, buffers.getBuffer(RenderType.entityTranslucent(getTextureLocation(entity))), 0xF000F0, (int) (255 * shown));
            }
            case HANDS -> {
                // Spread evenly over the circle; they come out and sink again.
                float shown = Mth.clamp(Math.min(age / 3, left / 5), 0, 1);
                for (int i = 0; i < HANDS; i++) {
                    float angle = i * 2.4f, r = width / 2 * 0.92f * Mth.sqrt((i + 0.5f) / HANDS);
                    pose.pushPose();
                    pose.translate(Mth.cos(angle) * r, (shown - 0.5f) * 1.5f, Mth.sin(angle) * r);
                    pose.mulPose(Axis.YP.rotation(angle));
                    pose.scale(1, 1.5f, 1);
                    Quads.square(pose, buffers.getBuffer(RenderType.entityTranslucent(HAND)), 0xF000F0, 230);
                    pose.popPose();
                }
            }
            case ARCANE -> ground(pose, buffers, ARCANE, width * Mth.clamp(age / 6, 0, 1), age * 1.5f, (int) (230 * Mth.clamp(left / 5, 0, 1)), entity.color(), 0.04f);
            case JUDGEMENT -> {
                // The limit stays in place; those of the three schools close in on the sword.
                float shown = Mth.clamp(age / 10, 0, 1), done = Mth.clamp(age / entity.lifetime(), 0, 1);
                ground(pose, buffers, ARCANE, width * shown, age * 0.2f, (int) (235 * shown), 0xE6D8FF, 0.05f);
                for (int i = 0; i < 3; i++) ground(pose, buffers, ARCANE, Math.max(4 + i * 2, width * shown * (0.9f - i * 0.12f) * (1 - done)), age * (i % 2 == 0 ? 1.2f : -1.2f), 200, SCHOOLS[i], 0.09f + i * 0.04f);
            }
            case LANE -> {
                float shown = Mth.clamp(age / 8, 0, 1);
                pose.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
                pose.translate(0, 0.05, height * shown / 2);
                pose.mulPose(Axis.XP.rotationDegrees(-90));
                pose.scale(width, height * shown, 1);
                Quads.square(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(LANE)), LightTexture.FULL_BRIGHT, (int) (150 + 60 * Mth.sin(age * 0.2f)), 0xC9A0FF);
            }
            case SWORD -> {
                pose.translate(0, 1.05 + 1.2 * Mth.clamp(1 - age / 4, 0, 1), 0);
                pose.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
                // The point of the drawing is in its upper right corner.
                pose.mulPose(Axis.ZP.rotationDegrees(-135));
                pose.scale(2.1f, 2.1f, 1.6f);
                items.renderStatic(godslayer, ItemDisplayContext.NONE, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, entity.level(), entity.getId());
            }
            case PULSE -> {
                float open = Mth.clamp(age / (entity.lifetime() * 0.75f), 0, 1), radius = width / 2 * open;
                int alpha = (int) (230 * Mth.clamp(left / 6, 0, 1));
                ground(pose, buffers, ARCANE, width * open, age, alpha, 0xFFFFFF, 0.12f);
                VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucentEmissive(WAVE));
                float side = 2 * radius * Mth.sin(Mth.PI / SIDES) * 1.02f;
                for (int i = 0; i < SIDES; i++) {
                    pose.pushPose();
                    pose.mulPose(Axis.YP.rotationDegrees(i * 360f / SIDES));
                    pose.translate(0, height / 2, radius);
                    pose.scale(side, height, 1);
                    Quads.part(pose, buffer, LightTexture.FULL_BRIGHT, alpha, 0xFFFFFF, i / 6f, (i + 1) / 6f);
                    pose.popPose();
                }
            }
            case PILLAR -> {
                float shown = Mth.clamp(Math.min(age / 2, left / 6), 0, 1);
                pose.translate(-0.5, 0, -0.5);
                BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION, partialTick, 1, entity.level().getGameTime(), 0, (int) height,
                        LIGHT, width * 0.4f * shown, width * 0.5f * shown);
            }
        }
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    /** Turning circle that lies on the ground. */
    private static void ground(PoseStack pose, MultiBufferSource buffers, ResourceLocation texture, float width, float turn, int alpha, int color, float height) {
        pose.pushPose();
        pose.translate(0, height, 0);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.scale(width, width, 1);
        Quads.square(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(texture)), LightTexture.FULL_BRIGHT, alpha, color);
        pose.popPose();
    }

    private void spikePart(PoseStack pose, MultiBufferSource buffers, int light, float width, float height, float y, DripstoneThickness part) {
        pose.pushPose();
        pose.translate(0, y, 0);
        pose.scale(width, height, width);
        pose.translate(-0.5, 0, -0.5);
        blocks.renderSingleBlock(SPIKE.setValue(PointedDripstoneBlock.THICKNESS, part), pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    @Override public ResourceLocation getTextureLocation(SpellVisual entity) {
        return switch (entity.kind()) {
            case HALO -> HALO;
            case RIFT -> RIFT;
            case HANDS -> HAND;
            case ARCANE, JUDGEMENT, PULSE -> ARCANE;
            case LANE -> LANE;
            default -> CIRCLE;
        };
    }

    /** Some are much larger than the entity. */
    @Override public boolean shouldRender(SpellVisual entity, Frustum frustum, double x, double y, double z) { return entity.kind() == SpellVisual.Kind.PILLAR || Math.max(entity.visualWidth(), entity.visualHeight()) > 5 || super.shouldRender(entity, frustum, x, y, z); }
}
