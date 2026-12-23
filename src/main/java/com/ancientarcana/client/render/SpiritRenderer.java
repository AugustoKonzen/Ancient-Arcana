package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.client.model.SpiritModel;
import com.ancientarcana.entity.RadiantSpirit;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

public final class SpiritRenderer extends MobRenderer<RadiantSpirit, SpiritModel> {
    private static final ResourceLocation TEXTURE = AncientArcana.id("textures/entity/radiant_spirit.png");

    public SpiritRenderer(EntityRendererProvider.Context context) { super(context, new SpiritModel(context.bakeLayer(SpiritModel.LAYER)), 0.25f); }

    @Override public ResourceLocation getTextureLocation(RadiantSpirit entity) { return TEXTURE; }
    @Override protected int getBlockLightLevel(RadiantSpirit entity, BlockPos pos) { return 15; }
}
