package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.client.model.CryptModel;
import com.ancientarcana.entity.DarkCreature;
import com.ancientarcana.entity.RestlessSoul;
import com.ancientarcana.entity.SpectralWarrior;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

import javax.annotation.Nullable;

/** Old bones, and what still glows in them. The spectral ones are seen through. */
public final class CryptMobRenderer<T extends Mob> extends MobRenderer<T, CryptModel<T>> {
    private final ResourceLocation texture, spectral;
    private final float scale;

    public CryptMobRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, float scale, float shadow) {
        super(context, new CryptModel<>(context.bakeLayer(layer)), shadow);
        String name = "textures/entity/" + layer.getModel().getPath();
        texture = AncientArcana.id(name + ".png");
        spectral = AncientArcana.id(name + "_spectral.png");
        this.scale = scale;
        RenderType glow = RenderType.eyes(AncientArcana.id(name + "_glow.png"));
        addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return glow; }
        });
    }

    private static boolean isSpectral(Mob entity) { return entity instanceof SpectralWarrior || entity instanceof DarkCreature dark && dark.isSpectral(); }

    @Override public ResourceLocation getTextureLocation(T entity) { return isSpectral(entity) ? spectral : texture; }
    @Override protected void scale(T entity, PoseStack pose, float partialTick) { pose.scale(scale, scale, scale); }
    @Override protected int getBlockLightLevel(T entity, BlockPos pos) { return entity instanceof RestlessSoul || isSpectral(entity) ? 13 : super.getBlockLightLevel(entity, pos); }

    @Nullable
    @Override
    protected RenderType getRenderType(T entity, boolean visible, boolean translucent, boolean outlined) {
        boolean ghost = visible && (entity instanceof RestlessSoul || isSpectral(entity));
        return ghost ? RenderType.entityTranslucent(getTextureLocation(entity)) : super.getRenderType(entity, visible, translucent, outlined);
    }
}
