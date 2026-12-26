package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.SpellVisual;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;

public final class SpellVisualRenderer extends EntityRenderer<SpellVisual> {
    private static final ResourceLocation CIRCLE = AncientArcana.id("textures/entity/summoning_circle.png");
    private static final ResourceLocation HALO = AncientArcana.id("textures/entity/radiant_circle.png");
    private static final ResourceLocation RIFT = AncientArcana.id("textures/entity/soul_circle.png");
    private static final ResourceLocation HAND = AncientArcana.id("textures/entity/spectral_hand.png");
    private static final int HANDS = 16;
    private static final float[] LIGHT = {1, 0.88f, 0.5f};
    private static final BlockState SPIKE = Blocks.POINTED_DRIPSTONE.defaultBlockState();
    private final BlockRenderDispatcher blocks;

    public SpellVisualRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockRenderDispatcher();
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
            default -> CIRCLE;
        };
    }

    /** Columns are much taller than the entity. */
    @Override public boolean shouldRender(SpellVisual entity, Frustum frustum, double x, double y, double z) { return entity.kind() == SpellVisual.Kind.PILLAR || super.shouldRender(entity, frustum, x, y, z); }
}
