package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.LightBolt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Camera-facing orb, larger for the lance. */
public final class LightBoltRenderer extends EntityRenderer<LightBolt> {
    private static final ResourceLocation TEXTURE = AncientArcana.id("textures/entity/light_bolt.png");

    public LightBoltRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override
    public void render(LightBolt entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float size = entity.isLance() ? 1.2f : 0.6f;
        pose.pushPose();
        pose.translate(0, entity.getBbHeight() / 2, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.mulPose(Axis.ZP.rotationDegrees((entity.tickCount + partialTick) * 25));
        pose.scale(size, size, size);
        Quads.square(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), LightTexture.FULL_BRIGHT, 255);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(LightBolt entity) { return TEXTURE; }
}
