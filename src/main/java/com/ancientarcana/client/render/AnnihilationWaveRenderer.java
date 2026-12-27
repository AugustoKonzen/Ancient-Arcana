package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.AnnihilationWave;
import com.ancientarcana.magic.SupremeArts;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Wall of light with a few fading ones behind it. Where a wall stopped it, there is a gap. */
public final class AnnihilationWaveRenderer extends EntityRenderer<AnnihilationWave> {
    private static final ResourceLocation TEXTURE = AncientArcana.id("textures/entity/arcane_wave.png");
    private static final int TRAIL = 5;

    public AnnihilationWaveRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override
    public void render(AnnihilationWave entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        int columns = entity.columns();
        float width = (float) SupremeArts.ANNIHILATION_WIDTH, height = (float) SupremeArts.ANNIHILATION_HEIGHT, step = width / columns, age = entity.tickCount + partialTick;
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(entity.getXRot()));
        for (int layer = TRAIL; layer >= 0; layer--) {
            float shown = Math.min(1, age / 3), scale = height * (1 - layer * 0.1f) * shown;
            int alpha = layer == 0 ? 235 : 150 - layer * 24;
            for (int i = 0; i < columns; i++) {
                if (!entity.isAlive(i)) continue;
                // From the left of whoever released it, as EnergyWave counts them; the middle goes ahead.
                float u = ((i + 0.5f) / columns - 0.5f) * 2;
                pose.pushPose();
                pose.translate(-u * width / 2, 0, -u * u * 1.2 - layer * 0.7);
                pose.scale(step * 1.05f, scale, 1);
                float slide = (age * 0.05f + layer * 0.13f) % 1;
                Quads.part(pose, buffer, LightTexture.FULL_BRIGHT, alpha, 0xFFFFFF, i / (float) columns + slide, (i + 1f) / columns + slide);
                pose.popPose();
            }
        }
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(AnnihilationWave entity) { return TEXTURE; }
    /** Much wider than the entity. */
    @Override public boolean shouldRender(AnnihilationWave entity, Frustum frustum, double x, double y, double z) { return true; }
}
