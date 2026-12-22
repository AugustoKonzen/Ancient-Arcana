package com.ancientarcana.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

final class Quads {
    private Quads() {}

    /** Unit square centered on the origin of the XY plane. */
    static void square(PoseStack pose, VertexConsumer buffer, int light, int alpha) {
        PoseStack.Pose last = pose.last();
        float[][] corners = {{-0.5f, -0.5f, 0, 1}, {0.5f, -0.5f, 1, 1}, {0.5f, 0.5f, 1, 0}, {-0.5f, 0.5f, 0, 0}};
        for (float[] c : corners) {
            buffer.vertex(last.pose(), c[0], c[1], 0).color(255, 255, 255, alpha).uv(c[2], c[3])
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(last.normal(), 0, 1, 0).endVertex();
        }
    }
}
