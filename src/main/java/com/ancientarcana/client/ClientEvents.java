package com.ancientarcana.client;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.client.screen.SpellMenuScreen;
import com.ancientarcana.item.weapon.DawncallerItem;
import com.ancientarcana.item.weapon.LichStaffItem;
import com.ancientarcana.magic.CastingFocus;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.network.AbilityPacket;
import com.ancientarcana.network.CastPacket;
import com.ancientarcana.network.Network;
import com.ancientarcana.registry.ModTags;
import com.ancientarcana.spell.Spell;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Translates input into cast requests. The server decides whether anything really happens. */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID, value = Dist.CLIENT)
public final class ClientEvents {
    private static final Method BLOCK_USE = ObfuscationReflectionHelper.findMethod(BlockBehaviour.class, "m_6227_",
            BlockState.class, Level.class, BlockPos.class, Player.class, InteractionHand.class, BlockHitResult.class);
    private static final Map<Class<?>, Boolean> INTERACTIVE = new ConcurrentHashMap<>();
    private static boolean holding;
    /** Number of the last press of any casting key, and those of the ones still held. */
    private static int presses, mainPress;
    /** Press of each Quick Cast key that has not been released yet as far as the server knows; 0 if none. */
    private static final int[] QUICK = new int[PlayerMagic.QUICK_SLOTS];
    /** Keys that must go up before they cast again: the game reports a held key as new clicks. */
    private static final boolean[] SPENT = new boolean[PlayerMagic.QUICK_SLOTS];

    private ClientEvents() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            holding = false;
            Arrays.fill(QUICK, 0);
            return;
        }
        while (ClientSetup.SPELL_MENU.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new SpellMenuScreen());
        }
        while (ClientSetup.ABILITY.consumeClick()) if (mc.screen == null) Network.toServer(new AbilityPacket());
        boolean clicked = false;
        while (ClientSetup.CAST.consumeClick()) clicked = true;
        if (clicked && !holding && mc.screen == null && shouldCast(mc, player)) {
            holding = true;
            Network.toServer(new CastPacket(SpellEngine.MAIN, mainPress = ++presses, true));
        }
        if (holding && (!ClientSetup.CAST.isDown() || mc.screen != null)) {
            holding = false;
            Network.toServer(new CastPacket(SpellEngine.MAIN, mainPress, false));
        }
        for (int slot = 0; slot < QUICK.length; slot++) quickCast(mc, player, slot);
    }

    private static void quickCast(Minecraft mc, LocalPlayer player, int slot) {
        KeyMapping key = ClientSetup.QUICK_CAST[slot];
        boolean clicked = false;
        while (key.consumeClick()) clicked = true;
        // An open screen lets go of every key, even of those that a finger is still on.
        if (mc.screen == null) {
            if (clicked && !SPENT[slot]) {
                SPENT[slot] = true;
                Spell spell = MagicCapability.get(player).quick(slot);
                if (spell != null && CastingFocus.canCast(player, spell) && !player.isHandsBusy() && !player.isUsingItem()) Network.toServer(new CastPacket(slot, QUICK[slot] = ++presses, true));
            }
            if (!key.isDown()) SPENT[slot] = false;
        }
        if (QUICK[slot] != 0 && (!key.isDown() || mc.screen != null)) {
            Network.toServer(new CastPacket(slot, QUICK[slot], false));
            QUICK[slot] = 0;
        }
    }

    private static boolean isQuickChanneling(LocalPlayer player) {
        for (int slot = 0; slot < QUICK.length; slot++) {
            Spell spell = MagicCapability.get(player).quick(slot);
            if (QUICK[slot] != 0 && spell != null && spell.isChanneled()) return true;
        }
        return false;
    }

    /** While casting shares the button with "use item", the vanilla action is suppressed. */
    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isUseItem() || mc.player == null || !sharesUseKey(mc)) return;
        if (holding || shouldCast(mc, mc.player) || isQuickChanneling(mc.player)) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void hideShadows(RenderPlayerEvent.Pre event) {
        if (ClientHooks.isShadow(event.getEntity().getId())) event.setCanceled(true);
    }

    private static boolean sharesUseKey(Minecraft mc) {
        return ClientSetup.CAST.getKey().equals(mc.options.keyUse.getKey());
    }

    private static boolean shouldCast(Minecraft mc, LocalPlayer player) {
        if (sharesUseKey(mc) && GhostStructure.takesClicks()) return false; // the click is for the projection
        if (!CastingFocus.canCast(player) || player.isHandsBusy() || MagicCapability.get(player).selected() == null) return false;
        // Sneaking leaves the button to the ability of the staff.
        if (sharesUseKey(mc) && player.isSecondaryUseActive() && (player.getMainHandItem().getItem() instanceof DawncallerItem || player.getMainHandItem().getItem() instanceof LichStaffItem
                || player.getMainHandItem().getItem() instanceof com.ancientarcana.item.weapon.ArcaneWeaponItem)) return false;
        return !sharesUseKey(mc) || !targetsInteraction(mc, player);
    }

    /** Chests, doors, villagers and the like keep their normal right click; sneaking always casts. */
    private static boolean targetsInteraction(Minecraft mc, LocalPlayer player) {
        HitResult hit = mc.hitResult;
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = player.level().getBlockState(blockHit.getBlockPos());
            boolean scriptorium = state.is(com.ancientarcana.registry.ModBlocks.ANCIENT_SCRIPTORIUM.get());
            boolean altar = state.is(com.ancientarcana.registry.BeyondBlocks.CONVERGENCE_ALTAR.get()) && player.getMainHandItem().isEmpty();
            return scriptorium || altar || !player.isSecondaryUseActive() && isInteractive(state);
        }
        if (hit instanceof EntityHitResult entityHit && !player.isSecondaryUseActive()) {
            Entity entity = entityHit.getEntity();
            boolean ownPet = entity instanceof OwnableEntity owned && player.getUUID().equals(owned.getOwnerUUID());
            return entity instanceof Merchant || entity instanceof Saddleable || entity instanceof ArmorStand || ownPet
                    || !(entity instanceof LivingEntity); // boats, minecarts, item frames...
        }
        return false;
    }

    /** A block is interactive when its class (vanilla or modded) overrides BlockBehaviour#use. */
    private static boolean isInteractive(BlockState state) {
        if (state.is(ModTags.CAST_THROUGH)) return false;
        return INTERACTIVE.computeIfAbsent(state.getBlock().getClass(), type -> {
            try {
                return type.getMethod(BLOCK_USE.getName(), BLOCK_USE.getParameterTypes()).getDeclaringClass() != BlockBehaviour.class;
            } catch (NoSuchMethodException e) {
                return false;
            }
        });
    }
}
