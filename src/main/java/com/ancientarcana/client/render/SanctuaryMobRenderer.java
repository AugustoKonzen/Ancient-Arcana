package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.client.model.SanctuaryModel;
import com.ancientarcana.entity.LightCreature;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

/** Worn armor, and what still glows in it. */
public final class SanctuaryMobRenderer<T extends Mob & LightCreature> extends MobRenderer<T, SanctuaryModel<T>> {
    private final ResourceLocation texture;
    private final float scale;

    public SanctuaryMobRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, float scale, float shadow) {
        super(context, new SanctuaryModel<>(context.bakeLayer(layer)), shadow);
        String name = layer.getModel().getPath();
        this.texture = AncientArcana.id("textures/entity/" + name + ".png");
        this.scale = scale;
        RenderType glow = RenderType.eyes(AncientArcana.id("textures/entity/" + name + "_glow.png"));
        addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return glow; }
        });
    }

    @Override public ResourceLocation getTextureLocation(T entity) { return texture; }
    @Override protected void scale(T entity, PoseStack pose, float partialTick) { pose.scale(scale, scale, scale); }
}
