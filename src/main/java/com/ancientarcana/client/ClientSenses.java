package com.ancientarcana.client;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.network.SensesPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.EXTEfx;

/** What the local player sees and hears while a spell disturbs their senses. */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID, value = Dist.CLIENT)
public final class ClientSenses {
    /** Last ticks of each effect, in which it fades away. */
    private static final int FLASH_FADE = 70, MUFFLE_FADE = 60, TURN_BACK = 25;
    /** Ticks in which the bang itself is heard clearly. */
    private static final int BANG = 6;
    /** OpenAL numbers its sources from 1; the game never has more than 255. */
    private static final int MAX_SOURCES = 512;

    private static int flash, muffle, muffleDelay, upsideDown;
    private static int lowPass;
    private static boolean filtering;

    private ClientSenses() {}

    public static void receive(SensesPacket.Kind kind, int ticks) {
        switch (kind) {
            case FLASH -> {
                flash = ticks;
                muffle = ticks + MUFFLE_FADE;
                muffleDelay = BANG;
            }
            case UPSIDE_DOWN -> upsideDown = ticks + TURN_BACK;
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        flash = muffle = upsideDown = 0;
        hear(0);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || Minecraft.getInstance().isPaused()) return;
        if (flash > 0) flash--;
        if (upsideDown > 0) upsideDown--;
        if (muffleDelay > 0) {
            muffleDelay--;
        } else if (muffle > 0) {
            muffle--;
            hear(Math.min(1, muffle / (float) MUFFLE_FADE));
        } else if (filtering) {
            hear(0);
        }
    }

    // ------------------------------------------------------------------ sight

    static void renderFlash(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        if (Minecraft.getInstance().screen == null) whiteOut(g, partialTick, width, height);
    }

    /** An open screen does not protect the eyes. */
    @SubscribeEvent
    public static void overScreens(ScreenEvent.Render.Post event) {
        if (Minecraft.getInstance().level != null) whiteOut(event.getGuiGraphics(), event.getPartialTick(), event.getScreen().width, event.getScreen().height);
    }

    private static void whiteOut(GuiGraphics g, float partialTick, int width, int height) {
        if (flash <= 0) return;
        float strength = Mth.clamp((flash - partialTick) / FLASH_FADE, 0, 1);
        // Players who asked the game for no flashes get a dimmer one.
        if (Minecraft.getInstance().options.hideLightningFlash().get()) strength *= 0.5f;
        int alpha = (int) (strength * 252);
        if (alpha < 4) return;
        g.pose().pushPose();
        g.pose().translate(0, 0, 1000);
        g.fill(0, 0, width, height, alpha << 24 | 0xFFFFFF);
        g.pose().popPose();
    }

    @SubscribeEvent
    public static void turnCamera(ViewportEvent.ComputeCameraAngles event) {
        if (upsideDown <= 0) return;
        float left = Mth.clamp((float) (upsideDown - event.getPartialTick()) / TURN_BACK, 0, 1);
        event.setRoll(event.getRoll() + 180 * left * left * (3 - 2 * left));
    }

    // ------------------------------------------------------------------ hearing

    /** Muffles every sound being played, from 0 (normal) to 1. Without the OpenAL extension nothing happens. */
    private static void hear(float strength) {
        if (strength <= 0 && !filtering) return;
        long context = ALC10.alcGetCurrentContext();
        if (context == 0 || !ALC10.alcIsExtensionPresent(ALC10.alcGetContextsDevice(context), "ALC_EXT_EFX")) return;
        // The sound engine, and the filter with it, may have been restarted.
        if (lowPass == 0 || !EXTEfx.alIsFilter(lowPass)) {
            lowPass = EXTEfx.alGenFilters();
            EXTEfx.alFilteri(lowPass, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
        }
        EXTEfx.alFilterf(lowPass, EXTEfx.AL_LOWPASS_GAIN, 1 - 0.5f * strength);
        EXTEfx.alFilterf(lowPass, EXTEfx.AL_LOWPASS_GAINHF, 1 - 0.99f * strength);
        for (int source = 1; source <= MAX_SOURCES; source++) {
            if (AL10.alIsSource(source)) AL10.alSourcei(source, EXTEfx.AL_DIRECT_FILTER, strength > 0 ? lowPass : EXTEfx.AL_FILTER_NULL);
        }
        AL10.alGetError();
        filtering = strength > 0;
    }
}
