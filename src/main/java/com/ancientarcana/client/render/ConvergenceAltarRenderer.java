package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.beyond.ConvergenceAltarBlockEntity;
import com.ancientarcana.beyond.ConvergenceStructure;
import com.ancientarcana.beyond.CorePedestalBlockEntity;
import com.ancientarcana.beyond.RiftData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The Catalyst on the altar, the beams, rings and growing tear of the ritual, and the open rift: a single oval instead of a piece per block.
 * Everything is drawn as if the entrance were to the south.
 */
public final class ConvergenceAltarRenderer implements BlockEntityRenderer<ConvergenceAltarBlockEntity> {
    private static final ResourceLocation COSMOS = AncientArcana.id("textures/entity/arcane_rift.png");
    private static final int SEGMENTS = 56;
    /** Height of the middle of the rift, and half of its size. */
    private static final float MIDDLE = 3, HALF_WIDTH = 1.42f, HALF_HEIGHT = 1.95f;
    private static final int QUARTER = RiftData.RITUAL_TICKS / 4;

    private final ItemRenderer items;

    public ConvergenceAltarRenderer(BlockEntityRendererProvider.Context context) { items = context.getItemRenderer(); }

    @Override public int getViewDistance() { return 128; }
    @Override public boolean shouldRenderOffScreen(ConvergenceAltarBlockEntity altar) { return true; }

    @Override
    public void render(ConvergenceAltarBlockEntity altar, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (altar.getLevel() == null) return;
        float time = altar.getLevel().getGameTime() % 100000 + partialTick;
        // It may have to wait for the other side at the end.
        float ritual = Math.min(altar.ritualTime(partialTick), RiftData.RITUAL_TICKS);
        float rise = ease((ritual - 2 * QUARTER) / QUARTER), tear = altar.hasRift() ? 1 : ease((ritual - 3 * QUARTER) / QUARTER);
        float heart = Mth.lerp(rise, 1.3f, MIDDLE);

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - altar.orientation().toYRot()));
        if (!altar.item().isEmpty() && tear < 0.9f) {
            pose.pushPose();
            pose.translate(0, heart + Mth.sin(time * 0.08f) * 0.05, 0);
            pose.mulPose(Axis.YP.rotationDegrees((time * 2 + Math.max(0, ritual) * rise * 6) % 360));
            float size = (0.7f + 0.35f * rise) * (1 - tear);
            pose.scale(size, size, size);
            items.renderStatic(altar.item(), ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, altar.getLevel(), 0);
            pose.popPose();
        }
        if (tear > 0) rift(pose, buffers, time, tear);
        if (ritual > QUARTER) {
            VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
            beams(altar, pose.last().pose(), glow, time, heart, ease((ritual - QUARTER) / 20) * (1 - 0.8f * tear));
            if (rise > 0) rings(pose, glow, time, heart, rise * (1 - 0.6f * tear));
        }
        pose.popPose();
    }

    private static float ease(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    // ------------------------------------------------------------------ rift

    /** Distance from the middle to the border: an oval that is never quite still nor regular. */
    private static float border(int segment, float time) {
        float a = segment * Mth.TWO_PI / SEGMENTS;
        return 1 + 0.045f * Mth.sin(3 * a + time * 0.05f) + 0.035f * Mth.sin(5 * a - time * 0.07f) + 0.04f * Mth.sin(11 * a + 1.7f) * Mth.sin(time * 0.03f + a) - 0.03f;
    }

    private static void rift(PoseStack pose, MultiBufferSource buffers, float time, float size) {
        pose.pushPose();
        pose.translate(0, MIDDLE, 0);
        // It opens as a crack.
        pose.scale(HALF_WIDTH * size * size, HALF_HEIGHT * size, 1);
        // A thin lens rather than a sheet, to be seen from the side too. This part writes its depth, or the clouds would cover it.
        VertexConsumer cosmos = buffers.getBuffer(RenderType.entityCutoutNoCull(COSMOS));
        for (int side = -1; side <= 1; side += 2) disc(pose.last(), cosmos, time, side * 0.16f * size, 0.55f, time * 0.0012f, time * 0.0007f, 255, 255);
        // A second sky moves over the first one, on both sides.
        VertexConsumer veil = buffers.getBuffer(RenderType.entityTranslucentEmissive(COSMOS));
        for (int side = -1; side <= 1; side += 2) disc(pose.last(), veil, time, side * 0.18f * size, 0.32f, -time * 0.002f, time * 0.0013f, 255, 110);

        Matrix4f matrix = pose.last().pose();
        // Light only adds to what is behind it, which under a bright sky would leave no gold.
        VertexConsumer gold = buffers.getBuffer(RenderType.debugQuads());
        for (int i = 0; i < SEGMENTS; i++) rim(matrix, gold, i, time, 0.9f, 0, 0.99f, 1);
        for (int i = 0; i < SEGMENTS; i++) rim(matrix, gold, i, time, 0.99f, 1, 1.04f, 0);
        VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
        for (int i = 0; i < SEGMENTS; i++) rim(matrix, glow, i, time, 1, 0.45f + 0.2f * Mth.sin(i * 0.9f + time * 0.12f), 1.14f, 0);
        pose.popPose();
    }

    private static void disc(PoseStack.Pose pose, VertexConsumer buffer, float time, float bulge, float scale, float u, float v, int bright, int alpha) {
        for (int i = 0; i < SEGMENTS; i++) {
            star(pose, buffer, i, 0, time, bulge, scale, u, v, bright, alpha);
            star(pose, buffer, i, 1, time, bulge, scale, u, v, bright * 2 / 3, alpha);
            star(pose, buffer, i + 1, 1, time, bulge, scale, u, v, bright * 2 / 3, alpha);
            star(pose, buffer, i + 1, 0, time, bulge, scale, u, v, bright, alpha);
        }
    }

    private static void star(PoseStack.Pose pose, VertexConsumer buffer, int segment, float radius, float time, float bulge, float scale, float u, float v, int bright, int alpha) {
        float a = segment * Mth.TWO_PI / SEGMENTS, r = radius * border(segment % SEGMENTS, time), x = Mth.cos(a) * r, y = Mth.sin(a) * r;
        buffer.vertex(pose.pose(), x, y, bulge * (1 - radius) + Math.signum(bulge) * 0.01f).color(bright, bright, bright, alpha).uv(0.5f + x * scale + u, 0.5f + y * scale * HALF_HEIGHT / HALF_WIDTH + v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0, 1, 0).endVertex();
    }

    /** A strip of golden light along the border, seen from both sides. */
    private static void rim(Matrix4f matrix, VertexConsumer buffer, int i, float time, float inner, float innerAlpha, float outer, float outerAlpha) {
        for (int side = 0; side < 2; side++) for (int c = 0; c < 4; c++) {
            int corner = side == 0 ? c : 3 - c, segment = i + (corner == 1 || corner == 2 ? 1 : 0);
            boolean out = corner >= 2;
            float a = segment * Mth.TWO_PI / SEGMENTS, r = border(segment % SEGMENTS, time) * (out ? outer : inner);
            buffer.vertex(matrix, Mth.cos(a) * r, Mth.sin(a) * r, side == 0 ? 0.02f : -0.02f).color(1, 0.78f, 0.35f, Math.max(0, out ? outerAlpha : innerAlpha)).endVertex();
        }
    }

    // ------------------------------------------------------------------ ritual

    private static void beams(ConvergenceAltarBlockEntity altar, Matrix4f matrix, VertexConsumer buffer, float time, float heart, float strength) {
        for (int i = 0; i < 3; i++) {
            BlockPos at = ConvergenceStructure.PEDESTALS.get(i);
            if (!(altar.getLevel().getBlockEntity(ConvergenceStructure.CIRCLE.at(altar.getBlockPos(), altar.orientation(), at)) instanceof CorePedestalBlockEntity pedestal)) continue;
            int school = CorePedestalBlockEntity.school(pedestal.item()), rgb = school == 0 ? Mth.hsvToRgb(time * 0.02f % 1, 0.7f, 1) : school == 1 ? 0xFFDC78 : 0xA060FF;
            Vector3f from = new Vector3f(at.getX(), 1.65f, at.getZ()), to = new Vector3f(0, heart, 0);
            float width = 0.05f + 0.015f * Mth.sin(time * 0.3f + i * 2);
            beam(matrix, buffer, from, to, width * 2.4f, rgb, strength * 0.25f);
            beam(matrix, buffer, from, to, width, rgb, strength * 0.7f);
        }
    }

    /** Two crossed strips, with both faces. */
    private static void beam(Matrix4f matrix, VertexConsumer buffer, Vector3f from, Vector3f to, float width, int rgb, float alpha) {
        Vector3f along = new Vector3f(to).sub(from).normalize(), side = new Vector3f(along).cross(0, 1, 0).normalize(), up = new Vector3f(side).cross(along);
        for (Vector3f across : new Vector3f[]{side.mul(width), up.mul(width)}) for (int face = 0; face < 2; face++) for (int c = 0; c < 4; c++) {
            int corner = face == 0 ? c : 3 - c;
            Vector3f p = new Vector3f(corner < 2 ? from : to);
            if (corner == 0 || corner == 3) p.add(across);
            else p.sub(across);
            buffer.vertex(matrix, p.x, p.y, p.z).color((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha).endVertex();
        }
    }

    /** Three broken circles that turn around the Catalyst. */
    private static void rings(PoseStack pose, VertexConsumer buffer, float time, float heart, float strength) {
        for (int ring = 0; ring < 3; ring++) {
            pose.pushPose();
            pose.translate(0, heart, 0);
            pose.mulPose(Axis.YP.rotationDegrees(time * (ring % 2 == 0 ? 3 : -4) % 360));
            pose.mulPose(Axis.XP.rotationDegrees(ring * 28 - 28));
            Matrix4f matrix = pose.last().pose();
            float radius = (0.85f + ring * 0.35f) * (0.5f + 0.5f * strength);
            for (int i = 0; i < 48; i++) {
                if (i % 12 > 8 - ring) continue;
                for (int face = 0; face < 2; face++) for (int c = 0; c < 4; c++) {
                    int corner = face == 0 ? c : 3 - c;
                    float a = (i + (corner == 1 || corner == 2 ? 1 : 0)) * Mth.TWO_PI / 48, r = radius + (corner >= 2 ? 0.07f : 0);
                    buffer.vertex(matrix, Mth.cos(a) * r, 0, Mth.sin(a) * r).color(ring == 1 ? 0.7f : 1, ring == 1 ? 0.45f : 0.8f, ring == 1 ? 1 : 0.4f, 0.8f * strength).endVertex();
                }
            }
            pose.popPose();
        }
    }
}
