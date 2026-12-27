package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.client.model.ArcanistModel;
import com.ancientarcana.entity.FirstArcanist;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** The First Arcanist, the Godslayer itself in its hand, and the circles of the convergence around it. */
public final class ArcanistRenderer extends MobRenderer<FirstArcanist, ArcanistModel> {
    private static final ResourceLocation TEXTURE = AncientArcana.id("textures/entity/the_first_arcanist.png"), CIRCLE = AncientArcana.id("textures/entity/arcane_circle.png");
    private static final RenderType GLOW = RenderType.eyes(AncientArcana.id("textures/entity/the_first_arcanist_glow.png")), UNBOUND = RenderType.eyes(AncientArcana.id("textures/entity/the_first_arcanist_unbound_glow.png"));
    private static final int[] SCHOOLS = {0xFF9A4A, 0xFFE9A0, 0xB070FF};

    public ArcanistRenderer(EntityRendererProvider.Context context) {
        super(context, new ArcanistModel(context.bakeLayer(ArcanistModel.LAYER)), 0.7f);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, FirstArcanist entity, float walk, float walkSpeed, float partialTick, float age, float headYaw, float headPitch) {
                if (entity.isInvisible()) return;
                getParentModel().renderToBuffer(pose, buffers.getBuffer(entity.isUnbound() ? UNBOUND : GLOW), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
                circles(pose, buffers, entity, age);
            }
        });
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, FirstArcanist entity, float walk, float walkSpeed, float partialTick, float age, float headYaw, float headPitch) {
                // During the Judgement the sword is in the ground.
                if (entity.action() != FirstArcanist.Action.JUDGEMENT) super.render(pose, buffers, light, entity, walk, walkSpeed, partialTick, age, headYaw, headPitch);
            }
        });
    }

    /** In the space of the model, where up is negative. */
    private static void circles(PoseStack pose, MultiBufferSource buffers, FirstArcanist entity, float age) {
        float unbound = entity.unboundProgress();
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucentEmissive(CIRCLE));
        if (unbound > 0) for (int i = 0; i < 3; i++) {
            float size = (3.6f - i * 0.9f) * unbound;
            pose.pushPose();
            pose.translate(0, -0.75, 0.75 + i * 0.04);
            pose.mulPose(Axis.ZP.rotationDegrees(age * (i % 2 == 0 ? 0.8f : -1.2f)));
            pose.scale(size, size, 1);
            Quads.square(pose, buffer, LightTexture.FULL_BRIGHT, 170, SCHOOLS[i]);
            pose.popPose();
        }
        if (entity.isGuarding()) for (int i = 0; i < 6; i++) {
            pose.pushPose();
            pose.translate(0, 0, 0);
            pose.mulPose(Axis.YP.rotationDegrees(age * 3 + i * 60));
            pose.translate(0, 0, -1.45);
            pose.scale(1.6f, 3, 1);
            Quads.square(pose, buffer, LightTexture.FULL_BRIGHT, 150, SCHOOLS[i % 3]);
            pose.popPose();
        }
    }

    @Override public ResourceLocation getTextureLocation(FirstArcanist entity) { return TEXTURE; }
    @Override protected int getBlockLightLevel(FirstArcanist entity, BlockPos pos) { return Math.max(entity.isUnbound() ? 12 : 7, super.getBlockLightLevel(entity, pos)); }
    /** It falls like anyone else, and does not turn red for long: what is left of it goes with the light. */
    @Override public boolean shouldRender(FirstArcanist entity, Frustum frustum, double x, double y, double z) { return entity.shouldRender(x, y, z) && frustum.isVisible(entity.getBoundingBoxForCulling().inflate(3)); }
}
