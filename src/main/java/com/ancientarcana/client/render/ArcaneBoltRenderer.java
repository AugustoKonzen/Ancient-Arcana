package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.ArcaneBolt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Spark of the color of its element, turning in front of the camera. */
public final class ArcaneBoltRenderer extends EntityRenderer<ArcaneBolt> {
    private static final ResourceLocation TEXTURE = AncientArcana.id("textures/entity/arcane_bolt.png");

    public ArcaneBoltRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override
    public void render(ArcaneBolt entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, entity.getBbHeight() / 2, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.YP.rotationDegrees(180));
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
        float age = entity.tickCount + partialTick;
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(age * (i == 0 ? 18 : -27)));
            pose.scale(0.8f - i * 0.3f, 0.8f - i * 0.3f, 1);
            pose.translate(0, 0, -0.02 * i);
            Quads.square(pose, buffer, LightTexture.FULL_BRIGHT, 255, i == 0 ? ArcaneBolt.color(entity.element()) : 0xFFFFFF);
            pose.popPose();
        }
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(ArcaneBolt entity) { return TEXTURE; }
}
