package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.client.model.WispModel;
import com.ancientarcana.entity.ElementalWisp;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

public final class WispRenderer extends MobRenderer<ElementalWisp, WispModel> {
    public WispRenderer(EntityRendererProvider.Context context) { super(context, new WispModel(context.bakeLayer(WispModel.LAYER)), 0.25f); }

    @Override public ResourceLocation getTextureLocation(ElementalWisp entity) { return AncientArcana.id("textures/entity/" + entity.affinity().wisp + "_wisp.png"); }
    @Override protected int getBlockLightLevel(ElementalWisp entity, BlockPos pos) { return 15; }
}
