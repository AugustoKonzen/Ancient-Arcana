package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.ElementalBolt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Camera-facing sprite of the affinity of the bolt. */
public final class ElementalBoltRenderer extends EntityRenderer<ElementalBolt> {
    public ElementalBoltRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override
    public void render(ElementalBolt entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, entity.getBbHeight() / 2, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.mulPose(Axis.ZP.rotationDegrees((entity.tickCount + partialTick) * 25));
        pose.scale(0.6f, 0.6f, 0.6f);
        Quads.square(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity))), LightTexture.FULL_BRIGHT, 255);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(ElementalBolt entity) { return AncientArcana.id("textures/entity/" + entity.affinity().getSerializedName() + "_bolt.png"); }
}
