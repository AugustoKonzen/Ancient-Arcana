package com.ancientarcana.client.render;

import com.ancientarcana.beyond.CorePedestalBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;

/** The Core floats over its pedestal, and higher during the ritual. */
public final class CorePedestalRenderer implements BlockEntityRenderer<CorePedestalBlockEntity> {
    private final ItemRenderer items;

    public CorePedestalRenderer(BlockEntityRendererProvider.Context context) { items = context.getItemRenderer(); }

    @Override
    public void render(CorePedestalBlockEntity pedestal, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (pedestal.item().isEmpty() || pedestal.getLevel() == null) return;
        float time = pedestal.getLevel().getGameTime() % 100000 + partialTick, lift = Mth.clamp(pedestal.ritualTime(partialTick) / 60, 0, 1);
        pose.pushPose();
        pose.translate(0.5, 1.2 + lift * lift * (3 - 2 * lift) * 0.45 + Mth.sin(time * 0.08f) * 0.05, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(time * 2 % 360));
        pose.scale(0.75f, 0.75f, 0.75f);
        items.renderStatic(pedestal.item(), ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, pedestal.getLevel(), 0);
        pose.popPose();
    }
}
