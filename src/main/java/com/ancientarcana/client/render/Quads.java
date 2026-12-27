package com.ancientarcana.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

final class Quads {
    private Quads() {}

    /** Unit square centered on the origin of the XY plane. */
    static void square(PoseStack pose, VertexConsumer buffer, int light, int alpha) { square(pose, buffer, light, alpha, 0xFFFFFF); }
    static void square(PoseStack pose, VertexConsumer buffer, int light, int alpha, int color) { part(pose, buffer, light, alpha, color, 0, 1); }

    /** The same square with only a vertical strip of the texture. */
    static void part(PoseStack pose, VertexConsumer buffer, int light, int alpha, int color, float left, float right) {
        PoseStack.Pose last = pose.last();
        float[][] corners = {{-0.5f, -0.5f, left, 1}, {0.5f, -0.5f, right, 1}, {0.5f, 0.5f, right, 0}, {-0.5f, 0.5f, left, 0}};
        for (float[] c : corners) {
            buffer.vertex(last.pose(), c[0], c[1], 0).color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).uv(c[2], c[3])
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(last.normal(), 0, 1, 0).endVertex();
        }
    }
}
