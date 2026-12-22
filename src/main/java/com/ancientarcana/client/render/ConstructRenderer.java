package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.client.model.ConstructModel;
import com.ancientarcana.entity.ElementalConstruct;
import com.ancientarcana.entity.ThePrimordial;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Stone body with runes that glow in the color of the current affinity. */
public final class ConstructRenderer<T extends ElementalConstruct> extends MobRenderer<T, ConstructModel<T>> {
    private final ResourceLocation texture;
    private final float scale;

    public ConstructRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, float scale, float shadow) {
        super(context, new ConstructModel<>(context.bakeLayer(layer)), shadow);
        String name = layer.getModel().getPath();
        this.texture = AncientArcana.id("textures/entity/" + name + ".png");
        this.scale = scale;
        addLayer(new Glow<>(this, AncientArcana.id("textures/entity/" + name + "_glow.png")));
    }

    @Override public ResourceLocation getTextureLocation(T entity) { return texture; }
    /** The Primordial rises from the ground when it is reborn. */
    @Override public Vec3 getRenderOffset(T entity, float partialTick) { return entity instanceof ThePrimordial boss ? new Vec3(0, (boss.risen(partialTick) - 1) * entity.getBbHeight() * 1.1, 0) : super.getRenderOffset(entity, partialTick); }
    @Override protected void scale(T entity, PoseStack pose, float partialTick) { pose.scale(scale, scale, scale); }

    private static final class Glow<T extends ElementalConstruct> extends RenderLayer<T, ConstructModel<T>> {
        private final RenderType type;

        Glow(RenderLayerParent<T, ConstructModel<T>> parent, ResourceLocation texture) {
            super(parent);
            type = RenderType.eyes(texture);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float walk, float walkSpeed, float partialTick, float age, float headYaw, float headPitch) {
            if (entity.isInvisible()) return;
            int color = entity.affinity().color;
            float pulse = 0.8f + 0.2f * net.minecraft.util.Mth.sin(age * 0.1f) + entity.raisedArms(partialTick) * 0.3f;
            getParentModel().renderToBuffer(pose, buffers.getBuffer(type), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    channel(color >> 16, pulse), channel(color >> 8, pulse), channel(color, pulse), 1);
        }

        private static float channel(int value, float pulse) { return Math.min(1, (value & 0xFF) / 255f * pulse); }
    }
}
