package com.ancientarcana.client;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.network.RiftPacket;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** What the local player sees and hears while a rift takes them: its sky closes in from the borders of the screen, and opens again on the other side. */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID, value = Dist.CLIENT)
public final class RiftSight {
    private static final ResourceLocation COSMOS = AncientArcana.id("textures/entity/arcane_rift.png");
    private static final int SEGMENTS = 48;
    /** Ticks to open again on the other side, and to let go of who stepped out. */
    private static final int ARRIVAL = 30, RELEASE = 8;

    private static boolean pulling;
    /** How far the rift has closed in, from 0 to 1, now and one tick ago; and how much it changes in a tick. */
    private static float pull, before, speed;
    private static Hum hum;

    private RiftSight() {}

    public static void receive(RiftPacket.Step step, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        switch (step) {
            case PULL -> {
                pulling = true;
                speed = (1 - pull) / Math.max(1, ticks);
                if (hum == null || !mc.getSoundManager().isActive(hum)) mc.getSoundManager().play(hum = new Hum());
            }
            case RELEASE -> {
                pulling = false;
                speed = -1f / RELEASE;
            }
            case CROSSED -> {
                pulling = false;
                pull = before = 1;
                speed = -1f / ARRIVAL;
                mc.getSoundManager().play(SimpleSoundInstance.forLocalAmbience(SoundEvents.PORTAL_TRAVEL, 1.3f, 0.2f));
            }
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        pulling = false;
        pull = before = 0;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        // The other side only opens once there is something to see.
        if (event.phase != TickEvent.Phase.END || mc.isPaused() || mc.screen instanceof ReceivingLevelScreen) return;
        before = pull;
        if (pulling || pull > 0) pull = Mth.clamp(pull + speed, 0, 1);
    }

    @SubscribeEvent
    public static void stretch(ViewportEvent.ComputeFov event) {
        float now = Mth.lerp((float) event.getPartialTick(), before, pull);
        if (now > 0 && event.usedConfiguredFov()) event.setFOV(event.getFOV() * (1 + 0.25 * now * now * Minecraft.getInstance().options.fovEffectScale().get()));
    }

    // ------------------------------------------------------------------ sight

    static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        float now = Mth.lerp(partialTick, before, pull);
        if (now <= 0 || gui.getMinecraft().level == null) return;
        float time = gui.getMinecraft().level.getGameTime() % 100000 + partialTick;
        // Beyond the corners of the screen at first, and almost shut at the end.
        float hole = Mth.lerp(now * now * (3 - 2 * now), 1.5f, 0.12f);
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        Matrix4f matrix = g.pose().last().pose();

        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, COSMOS);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (int i = 0; i < SEGMENTS; i++) {
            cosmos(matrix, buffer, i, width, height, time, hole * 0.55f, 0, hole, now * 0.75f);
            cosmos(matrix, buffer, i, width, height, time, hole, now * 0.75f, hole + 1.6f, 0.95f);
        }
        BufferUploader.drawWithShader(buffer.end());

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < SEGMENTS; i++) {
            gold(matrix, buffer, i, width, height, time, hole * 0.9f, 0, hole, now * 0.6f);
            gold(matrix, buffer, i, width, height, time, hole, now * 0.6f, hole * 1.12f, 0);
        }
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    /** An oval as uneven as the rift itself; at 1 it touches the borders of the screen. */
    private static float border(int segment, float time) {
        float a = segment % SEGMENTS * Mth.TWO_PI / SEGMENTS;
        return 1 + 0.05f * Mth.sin(3 * a + time * 0.08f) + 0.04f * Mth.sin(5 * a - time * 0.11f) + 0.03f * Mth.sin(9 * a + time * 0.06f);
    }

    private static void cosmos(Matrix4f matrix, BufferBuilder buffer, int i, int width, int height, float time, float inner, float innerAlpha, float outer, float outerAlpha) {
        for (int corner = 0; corner < 4; corner++) {
            int segment = i + (corner == 1 || corner == 2 ? 1 : 0);
            boolean out = corner >= 2;
            float a = segment * Mth.TWO_PI / SEGMENTS, r = (out ? outer : inner) * border(segment, time), x = Mth.cos(a) * r, y = Mth.sin(a) * r;
            // The sky turns slowly, with square stars on any screen.
            float across = x * width / height, turn = time * 0.004f, cos = Mth.cos(turn), sin = Mth.sin(turn);
            buffer.vertex(matrix, width * (0.5f + x / 2), height * (0.5f + y / 2), 0).uv(0.5f + (across * cos - y * sin) * 0.5f, 0.5f + (across * sin + y * cos) * 0.5f).color(1, 1, 1, out ? outerAlpha : innerAlpha).endVertex();
        }
    }

    private static void gold(Matrix4f matrix, BufferBuilder buffer, int i, int width, int height, float time, float inner, float innerAlpha, float outer, float outerAlpha) {
        for (int corner = 0; corner < 4; corner++) {
            int segment = i + (corner == 1 || corner == 2 ? 1 : 0);
            boolean out = corner >= 2;
            float a = segment * Mth.TWO_PI / SEGMENTS, r = (out ? outer : inner) * border(segment, time);
            buffer.vertex(matrix, width * (0.5f + Mth.cos(a) * r / 2), height * (0.5f + Mth.sin(a) * r / 2), 0).color(1, 0.78f, 0.35f, out ? outerAlpha : innerAlpha).endVertex();
        }
    }

    // ------------------------------------------------------------------ hearing

    /** Grows with the pull and dies with it. */
    private static final class Hum extends AbstractTickableSoundInstance {
        private Hum() {
            super(SoundEvents.PORTAL_TRIGGER, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            relative = true;
            attenuation = Attenuation.NONE;
            tick();
        }

        @Override
        public void tick() {
            if (!pulling && pull <= 0) stop();
            volume = 0.15f + 0.45f * pull;
            pitch = 0.8f + 0.7f * pull;
        }
    }
}
