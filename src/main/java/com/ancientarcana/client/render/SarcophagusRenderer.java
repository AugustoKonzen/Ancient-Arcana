package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.SarcophagusBlock;
import com.ancientarcana.block.SarcophagusBlockEntity;
import com.ancientarcana.registry.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/** The lid of a sarcophagus, that slides to one side. The rest is a plain block model. */
public final class SarcophagusRenderer implements BlockEntityRenderer<SarcophagusBlockEntity> {
    /** Lids two blocks long, over the head block and the one to the north. */
    public static final ResourceLocation FUNERARY = AncientArcana.id("block/funerary_sarcophagus_lid"), ANCIENT = AncientArcana.id("block/ancient_sarcophagus_lid");
    private static final float SLIDE = 0.55f, TILT = 24;
    private final BlockRenderDispatcher blocks;

    public SarcophagusRenderer(BlockEntityRendererProvider.Context context) { blocks = context.getBlockRenderDispatcher(); }

    @Override
    public void render(SarcophagusBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = entity.getBlockState();
        if (!state.getValue(SarcophagusBlock.HEAD)) return;
        float open = Mth.sin(entity.lid(partialTick) * Mth.HALF_PI);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.getValue(SarcophagusBlock.FACING).toYRot()));
        // First over the edge, and then leaning on it.
        pose.translate(open * SLIDE, 0.63 - 0.1 * Math.max(0, open - 0.5), 0);
        pose.mulPose(Axis.ZP.rotationDegrees(-TILT * Math.max(0, open * 2 - 1)));
        pose.translate(-0.5, -0.63, -0.5);
        blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null,
                Minecraft.getInstance().getModelManager().getModel(state.is(ModBlocks.ANCIENT_SARCOPHAGUS.get()) ? ANCIENT : FUNERARY), 1, 1, 1, light, overlay);
        pose.popPose();
    }
}
