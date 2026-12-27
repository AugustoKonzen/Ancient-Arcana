package com.ancientarcana.client;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.beyond.ArcaneRiftBlock;
import com.ancientarcana.beyond.ConvergenceStructure;
import com.ancientarcana.beyond.ConvergenceStructure.Kind;
import com.ancientarcana.beyond.ConvergenceStructure.Part;
import com.ancientarcana.registry.BeyondBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Projection of the Arcane Convergence over the world, asked for in the grimoire. It first follows the crosshair; once fixed, it shows
 * what is missing and what is in the way, until everything is in place. Only the reader sees it, and the server knows nothing about it.
 */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID, value = Dist.CLIENT)
public final class GhostStructure {
    private enum Mode { OFF, PLACING, FIXED }

    private static final ConvergenceStructure SHAPE = ConvergenceStructure.CIRCLE;
    private static final double REACH = 24, SIGHT = 96;

    private static final int PER_ROW = 5;

    private static Mode mode = Mode.OFF;
    @Nullable private static BlockPos altar;
    private static Direction facing = Direction.NORTH;
    @Nullable private static ResourceKey<Level> dimension;
    /** The click that fixed or cancelled the projection must do nothing else until it is released. */
    private static boolean swallow;

    private static final List<Part> missing = new ArrayList<>(), wrong = new ArrayList<>();
    private static final List<BlockPos> obstructed = new ArrayList<>();
    private static boolean visible;

    private GhostStructure() {}

    public static boolean isActive() { return mode != Mode.OFF; }

    /** Whether the "use" button belongs to the projection for now. */
    public static boolean takesClicks() { return mode == Mode.PLACING || swallow; }

    public static void start() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        mode = Mode.PLACING;
        dimension = player.level().dimension();
        altar = null;
    }

    public static void stop() {
        mode = Mode.OFF;
        altar = null;
        missing.clear();
        wrong.clear();
        obstructed.clear();
    }

    // ------------------------------------------------------------------ state

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.keyUse.isDown()) swallow = false;
        if (mode == Mode.OFF) return;
        if (mc.level == null || mc.player == null || mc.level.dimension() != dimension) {
            stop();
            return;
        }
        if (mode == Mode.PLACING) aim(mc.player);
        inspect(mc.level);
        if (mode == Mode.FIXED && visible && missing.isEmpty() && wrong.isEmpty() && obstructed.isEmpty()) {
            mc.player.displayClientMessage(Component.translatable("ghost.ancientarcana.complete").withStyle(ChatFormatting.LIGHT_PURPLE), false);
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.2f, 0.7f));
            stop();
        }
    }

    private static void aim(LocalPlayer player) {
        altar = null;
        if (!(player.pick(REACH, 1, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockState target = player.level().getBlockState(hit.getBlockPos());
        if (target.is(BeyondBlocks.CONVERGENCE_ALTAR.get())) {
            altar = hit.getBlockPos();
            facing = SHAPE.orientation(player.level(), altar, player.getDirection());
            return;
        }
        // The foundation, two blocks below the altar, rests on the ground.
        altar = (target.canBeReplaced() ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection())).above(2);
        facing = player.getDirection();
    }

    /** Compares the world with the plan. */
    private static void inspect(Level level) {
        missing.clear();
        wrong.clear();
        obstructed.clear();
        visible = altar != null && level.hasChunksAt(altar.offset(-5, 0, -5), altar.offset(5, 5, 5));
        if (!visible) return;
        // The pedestals may be on any three sides.
        if (mode == Mode.FIXED) facing = SHAPE.orientation(level, altar, facing);
        for (Part part : SHAPE.parts()) {
            BlockState state = level.getBlockState(SHAPE.at(altar, facing, part.offset()));
            if (part.matches(state)) continue;
            if (state.canBeReplaced()) missing.add(part);
            else wrong.add(part);
        }
        for (BlockPos local : SHAPE.interior()) {
            BlockPos pos = SHAPE.at(altar, facing, local);
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !(state.getBlock() instanceof ArcaneRiftBlock)) obstructed.add(pos);
        }
        for (BlockPos local : SHAPE.access()) {
            BlockPos pos = SHAPE.at(altar, facing, local);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) obstructed.add(pos);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void use(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isUseItem() || !takesClicks() || mc.player == null) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (swallow) return;
        if (mc.player.isSecondaryUseActive()) stop();
        else if (altar != null) {
            mode = Mode.FIXED;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1));
        } else return;
        swallow = true;
    }

    @SubscribeEvent
    public static void leave(ClientPlayerNetworkEvent.LoggingOut event) { stop(); }

    // ------------------------------------------------------------------ in the world

    /** Everything drawn through it becomes translucent and tinted. */
    private static final class Veil extends VertexConsumerWrapper {
        private final float red, green, blue, alpha;

        Veil(VertexConsumer parent, float red, float green, float blue, float alpha) {
            super(parent);
            this.red = red;
            this.green = green;
            this.blue = blue;
            this.alpha = alpha;
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            parent.color((int) (r * red), (int) (g * green), (int) (b * blue), (int) (a * alpha));
            return this;
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || mode == Mode.OFF || altar == null || !visible) return;
        Vec3 camera = event.getCamera().getPosition();
        if (altar.distToCenterSqr(camera) > SIGHT * SIGHT) return;
        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        float pulse = 0.5f + 0.12f * Mth.sin((mc.level.getGameTime() % 100000 + event.getPartialTick()) * 0.12f);
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        VertexConsumer sheet = buffers.getBuffer(Sheets.translucentCullBlockSheet());
        VertexConsumer ghost = new Veil(sheet, 0.85f, 0.85f, 1, pulse), blocked = new Veil(sheet, 1, 0.3f, 0.3f, pulse);
        for (Part part : missing) block(mc, pose, part, type -> ghost, 0.92f);
        for (Part part : wrong) block(mc, pose, part, type -> blocked, 1.04f);
        buffers.endBatch(Sheets.translucentCullBlockSheet());

        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        for (Part part : wrong) LevelRenderer.renderLineBox(pose, lines, new AABB(SHAPE.at(altar, facing, part.offset())).inflate(0.02), 1, 0.2f, 0.2f, 1);
        for (BlockPos pos : obstructed) LevelRenderer.renderLineBox(pose, lines, new AABB(pos).inflate(0.02), 1, 0.2f, 0.2f, 1);
        if (mode == Mode.PLACING) LevelRenderer.renderLineBox(pose, lines, new AABB(altar).inflate(0.02), 0.75f, 0.45f, 1, 1);
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }

    private static void block(Minecraft mc, PoseStack pose, Part part, MultiBufferSource buffers, float size) {
        BlockPos pos = SHAPE.at(altar, facing, part.offset());
        pose.pushPose();
        pose.translate(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        pose.scale(size, size, size);
        pose.translate(-0.5, -0.5, -0.5);
        mc.getBlockRenderer().renderSingleBlock(part.state(facing), pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    // ------------------------------------------------------------------ on the screen

    /** How much is done and what is left, below the mana bar. */
    static void renderHud(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mode == Mode.OFF || mc.options.hideGui || mc.player == null) return;
        int x = 6, y = MagicHud.BOTTOM + 4, total = SHAPE.parts().size(), done = total - missing.size() - wrong.size();
        Map<Kind, Integer> left = new EnumMap<>(Kind.class);
        for (Part part : missing) left.merge(part.kind(), 1, Integer::sum);
        for (Part part : wrong) left.merge(part.kind(), 1, Integer::sum);

        List<Component> notes = new ArrayList<>();
        if (mode == Mode.PLACING) {
            Component use = mc.options.keyUse.getTranslatedKeyMessage();
            if (altar == null) notes.add(Component.translatable("ghost.ancientarcana.aim").withStyle(ChatFormatting.GRAY));
            else notes.add(Component.translatable("ghost.ancientarcana.place", use).withStyle(ChatFormatting.GREEN));
            notes.add(Component.translatable("ghost.ancientarcana.cancel", mc.options.keyShift.getTranslatedKeyMessage(), use).withStyle(ChatFormatting.GRAY));
        } else if (!visible) notes.add(Component.translatable("ghost.ancientarcana.elsewhere").withStyle(ChatFormatting.GRAY));
        int inTheWay = wrong.size() + obstructed.size();
        if (inTheWay > 0) notes.add(Component.translatable("ghost.ancientarcana.blocked", inTheWay).withStyle(ChatFormatting.RED));

        int inner = 116;
        for (Component note : notes) inner = Math.max(inner, mc.font.width(note));
        int bottom = y + 16 + (visible ? 14 : 0) + (left.isEmpty() ? 0 : 11 + (left.size() + PER_ROW - 1) / PER_ROW * 19) + notes.size() * 10 + 3;
        g.fill(x, y, x + inner + 10, bottom, 0xFF6B4A1E);
        g.fill(x + 1, y + 1, x + inner + 9, bottom - 1, 0xE0140C20);
        x += 5;
        y += 4;
        g.drawString(mc.font, Component.translatable("ghost.ancientarcana.title"), x, y, 0xC79BFF);
        y += 12;
        if (visible) {
            g.fill(x, y, x + inner, y + 11, 0xFF2A1238);
            g.fillGradient(x + 1, y + 1, x + 1 + (inner - 2) * done / total, y + 10, 0xFFB877F2, 0xFF6A25A8);
            g.drawCenteredString(mc.font, done + " / " + total, x + inner / 2, y + 2, 0xFFFFFF);
            y += 14;
        }
        if (!left.isEmpty()) {
            g.drawString(mc.font, Component.translatable("ghost.ancientarcana.missing"), x, y, 0xE0D8F0);
            y += 11;
            int i = 0;
            for (var entry : left.entrySet()) {
                ItemStack stack = new ItemStack(entry.getKey().block());
                int at = x + i % PER_ROW * 24, row = y + i / PER_ROW * 19;
                g.renderItem(stack, at, row);
                g.renderItemDecorations(mc.font, stack, at, row, String.valueOf(entry.getValue()));
                i++;
            }
            y += (left.size() + PER_ROW - 1) / PER_ROW * 19;
        }
        for (Component note : notes) {
            g.drawString(mc.font, note, x, y, 0xFFFFFF);
            y += 10;
        }
    }
}
