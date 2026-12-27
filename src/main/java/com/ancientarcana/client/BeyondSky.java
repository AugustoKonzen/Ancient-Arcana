package com.ancientarcana.client;

import com.ancientarcana.AncientArcana;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import javax.annotation.Nullable;

/** Sky of The Arcane Beyond: a dark dome with stars and slow nebulae, without sun, moon, clouds or rain. */
public final class BeyondSky extends DimensionSpecialEffects {
    private static final ResourceLocation[] NEBULAE = {AncientArcana.id("textures/environment/arcane_nebula_0.png"), AncientArcana.id("textures/environment/arcane_nebula_1.png")};
    /** Texture, size, yaw, pitch and speed of each. */
    private static final float[][] CLOUDS = {{0, 62, 20, 52, 1}, {1, 74, 140, 40, -0.7f}, {0, 48, 245, 24, 0.6f}, {1, 55, 310, 68, -1.2f}, {1, 42, 80, 14, 0.8f}};
    private static final float[] ZENITH = {0.045f, 0.03f, 0.11f}, DEPTH = {0.03f, 0.015f, 0.07f};
    private static final int STARS = 1400, SEGMENTS = 24;

    @Nullable private VertexBuffer stars;
    /** Whatever goes wrong with this sky, the game can still draw its own. */
    private boolean failed;

    public BeyondSky() { super(Float.NaN, false, SkyType.NORMAL, false, false); }

    @Override public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) { return color; }
    @Override public boolean isFoggyAt(int x, int y) { return false; }
    @Nullable @Override public float[] getSunriseColor(float time, float partialTick) { return null; }
    @Override public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack pose, double x, double y, double z, Matrix4f projection) { return true; }
    @Override public boolean renderSnowAndRain(ClientLevel level, int ticks, float partialTick, LightTexture light, double x, double y, double z) { return true; }
    @Override public boolean tickRain(ClientLevel level, int ticks, Camera camera) { return true; }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, PoseStack pose, Camera camera, Matrix4f projection, boolean foggy, Runnable setupFog) {
        if (failed) return false;
        if (foggy || camera.getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE) return true;
        try {
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            dome(pose.last().pose());
            float time = (level.getGameTime() % 1728000 + partialTick) / 20;
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            FogRenderer.setupNoFog();
            nebulae(pose, time);
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(18));
            pose.mulPose(Axis.YP.rotationDegrees(time * 0.05f % 360));
            stars(pose.last().pose(), projection);
            pose.popPose();
        } catch (RuntimeException e) {
            failed = true;
            com.mojang.logging.LogUtils.getLogger().error("The sky of the Arcane Beyond could not be drawn", e);
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            setupFog.run();
        }
        return true;
    }

    /** From the color of the fog at the horizon to the dark above and below. */
    private static void dome(Matrix4f pose) {
        float[] horizon = RenderSystem.getShaderFogColor();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        float[] heights = {-90, -35, -8, 12, 45, 90};
        float[] blend = {1, 0.75f, 0, 0, 0.7f, 1};
        for (int ring = 0; ring < heights.length - 1; ring++) {
            buffer.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i <= SEGMENTS; i++) for (int k = 0; k < 2; k++) {
                float pitch = heights[ring + k] * Mth.DEG_TO_RAD, yaw = i * Mth.TWO_PI / SEGMENTS, mix = blend[ring + k];
                float[] end = heights[ring + k] < 0 ? DEPTH : ZENITH;
                buffer.vertex(pose, 100 * Mth.cos(pitch) * Mth.cos(yaw), 100 * Mth.sin(pitch), 100 * Mth.cos(pitch) * Mth.sin(yaw))
                        .color(Mth.lerp(mix, horizon[0], end[0]), Mth.lerp(mix, horizon[1], end[1]), Mth.lerp(mix, horizon[2], end[2]), 1).endVertex();
            }
            BufferUploader.drawWithShader(buffer.end());
        }
    }

    private static void nebulae(PoseStack pose, float time) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        for (float[] cloud : CLOUDS) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees((cloud[2] + time * 0.03f * cloud[4]) % 360));
            pose.mulPose(Axis.XP.rotationDegrees(cloud[3] - 90));
            pose.mulPose(Axis.YP.rotationDegrees(time * 0.05f * cloud[4] % 360));
            Matrix4f matrix = pose.last().pose();
            float size = cloud[1], breath = 0.55f + 0.1f * Mth.sin(time * 0.05f + cloud[2]);
            RenderSystem.setShaderColor(1, 1, 1, breath);
            RenderSystem.setShaderTexture(0, NEBULAE[(int) cloud[0]]);
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            buffer.vertex(matrix, -size, 90, -size).uv(0, 0).endVertex();
            buffer.vertex(matrix, size, 90, -size).uv(1, 0).endVertex();
            buffer.vertex(matrix, size, 90, size).uv(1, 1).endVertex();
            buffer.vertex(matrix, -size, 90, size).uv(0, 1).endVertex();
            BufferUploader.drawWithShader(buffer.end());
            pose.popPose();
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    private void stars(Matrix4f pose, Matrix4f projection) {
        if (stars == null) {
            BufferBuilder buffer = Tesselator.getInstance().getBuilder();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            RandomSource random = RandomSource.create(7411);
            for (int i = 0; i < STARS; i++) {
                Vector3f at = new Vector3f((float) random.nextGaussian(), (float) random.nextGaussian(), (float) random.nextGaussian());
                if (at.lengthSquared() < 0.01f) continue;
                at.normalize();
                Vector3f side = new Vector3f(at).cross(Math.abs(at.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize(), up = new Vector3f(at).cross(side);
                float size = 0.12f + random.nextFloat() * random.nextFloat() * 0.35f, bright = 0.45f + random.nextFloat() * 0.55f, tint = random.nextFloat();
                float red = tint < 0.2f ? 1 : 0.8f, green = tint < 0.2f ? 0.88f : 0.84f, blue = tint < 0.2f ? 0.6f : 1;
                at.mul(98);
                for (int c = 0; c < 4; c++) {
                    float a = c == 0 || c == 3 ? -size : size, b = c < 2 ? -size : size;
                    buffer.vertex(at.x + side.x * a + up.x * b, at.y + side.y * a + up.y * b, at.z + side.z * a + up.z * b).color(red, green, blue, bright).endVertex();
                }
            }
            stars = new VertexBuffer(VertexBuffer.Usage.STATIC);
            stars.bind();
            stars.upload(buffer.end());
        } else stars.bind();
        stars.drawWithShader(pose, projection, java.util.Objects.requireNonNull(GameRenderer.getPositionColorShader()));
        VertexBuffer.unbind();
    }
}
