package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.function.Predicate;

/** Camera-facing orb, larger for some of them. */
public final class OrbRenderer<T extends Entity> extends EntityRenderer<T> {
    private final ResourceLocation texture;
    private final Predicate<T> large;

    public OrbRenderer(EntityRendererProvider.Context context, String name, Predicate<T> large) {
        super(context);
        texture = AncientArcana.id("textures/entity/" + name + ".png");
        this.large = large;
    }

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float size = large.test(entity) ? 1.2f : 0.6f;
        pose.pushPose();
        pose.translate(0, entity.getBbHeight() / 2, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.mulPose(Axis.ZP.rotationDegrees((entity.tickCount + partialTick) * 25));
        pose.scale(size, size, size);
        Quads.square(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), LightTexture.FULL_BRIGHT, 255);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(T entity) { return texture; }
}
