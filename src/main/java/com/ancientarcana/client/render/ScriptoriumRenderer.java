package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.ScriptoriumBlock;
import com.ancientarcana.block.ScriptoriumBlockEntity;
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
import net.minecraft.world.phys.Vec3;

/** The grimoire floating over the pedestal, tilted towards its reader. The table itself is a plain block model. */
public final class ScriptoriumRenderer implements BlockEntityRenderer<ScriptoriumBlockEntity> {
    /** Open book centered on the block, read from the north. */
    public static final ResourceLocation BOOK = AncientArcana.id("block/ancient_scriptorium_book");
    private static final float HEIGHT = 22 / 16f, BOB = 0.05f, TILT = 35;
    private final BlockRenderDispatcher blocks;

    public ScriptoriumRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(ScriptoriumBlockEntity table, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = table.getBlockState();
        if (!state.getValue(ScriptoriumBlock.HAS_GRIMOIRE)) return;
        Vec3 center = ScriptoriumBlock.center(state, table.getBlockPos()).subtract(Vec3.atLowerCornerOf(table.getBlockPos()));
        pose.pushPose();
        pose.translate(center.x, HEIGHT + BOB * Mth.sin(table.bookAge(partialTick) * 0.1f), center.z);
        pose.mulPose(Axis.YP.rotation(table.bookYaw(partialTick)));
        pose.mulPose(Axis.XP.rotationDegrees(-TILT));
        pose.translate(-0.5, -0.5, -0.5);
        blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null,
                Minecraft.getInstance().getModelManager().getModel(BOOK), 1, 1, 1, light, overlay);
        pose.popPose();
    }
}
