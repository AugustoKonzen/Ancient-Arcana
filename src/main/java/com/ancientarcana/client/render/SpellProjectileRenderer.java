package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.SpellProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Camera-facing glowing sprite. */
public final class SpellProjectileRenderer<T extends SpellProjectile> extends EntityRenderer<T> {
    private final ResourceLocation texture;
    private final float size;

    public SpellProjectileRenderer(EntityRendererProvider.Context context, String name, float size) {
        super(context);
        this.texture = AncientArcana.id("textures/entity/" + name + ".png");
        this.size = size;
    }

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, entity.getBbHeight() / 2, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.mulPose(Axis.ZP.rotationDegrees((entity.tickCount + partialTick) * 20));
        pose.scale(size, size, size);
        Quads.square(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), 0xF000F0, 255);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(T entity) { return texture; }
}
