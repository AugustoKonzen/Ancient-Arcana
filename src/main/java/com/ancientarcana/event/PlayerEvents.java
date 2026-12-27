package com.ancientarcana.event;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.beyond.CorePedestalBlockEntity;
import com.ancientarcana.block.ScriptoriumBlock;
import com.ancientarcana.item.weapon.AbilityWeaponItem;
import com.ancientarcana.magic.*;
import com.ancientarcana.registry.BeyondBlocks;
import com.ancientarcana.registry.ModAdvancements;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.Spells;
import com.ancientarcana.spell.darkness.RaiseDeadSpell;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Life cycle of the player's magic state and head catalysts. */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID)
public final class PlayerEvents {
    private PlayerEvents() {}

    @Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void registerCapabilities(RegisterCapabilitiesEvent event) {
            event.register(PlayerMagic.class);
        }
    }

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (!(event.getObject() instanceof Player)) return;
        MagicCapability.Provider provider = new MagicCapability.Provider();
        event.addCapability(MagicCapability.KEY, provider);
        event.addListener(provider::invalidate);
    }

    @SubscribeEvent
    public static void clone(PlayerEvent.Clone event) {
        Player original = event.getOriginal();
        original.reviveCaps();
        PlayerMagic copy = MagicCapability.get(event.getEntity());
        copy.load(MagicCapability.get(original).save());
        if (event.isWasDeath()) {
            copy.setShield(0);
            copy.setWard(0);
            // The new body has the abilities of any other.
            copy.flight = false;
        }
        original.invalidateCaps();
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) { sync(event.getEntity()); }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) { sync(event.getEntity()); }

    @SubscribeEvent
    public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MagicCapability.get(player).dash = null;
            SpellEngine.endChannel(player);
            SupremeCasting.cancel(player);
        }
        sync(event.getEntity());
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        // The interrupted channel still pays its cooldown.
        if (event.getEntity() instanceof ServerPlayer player) {
            SpellEngine.endChannel(player);
            SupremeCasting.cancel(player);
        }
    }

    private static void sync(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        SpellEngine.sync(serverPlayer);
        DisguiseEvents.sync(serverPlayer);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            if (event.player instanceof ServerPlayer player) Displacement.beforeFlightTick(player);
            return;
        }
        if (event.player.isUsingItem() && event.player.getUsedItemHand() == InteractionHand.OFF_HAND && AbilityWeaponItem.isTwoHanded(event.player.getMainHandItem())) event.player.stopUsingItem();
        if (event.player instanceof ServerPlayer player) {
            // The game lets the health stay over a maximum that went down.
            if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
            SpellEngine.tick(player);
            if (player.tickCount % 20 == 0) {
                discoverHearts(player);
                discoverAscendance(player);
            }
        } else MagicCapability.get(event.player).tickCooldowns(); // client-side prediction for the HUD
    }

    /** Opens the last pages of the grimoire, once and forever. The Heart is proof enough, whoever tore it out; so is having been there when it was. */
    private static void discoverAscendance(ServerPlayer player) {
        PlayerMagic magic = MagicCapability.get(player);
        if (magic.knowsAscendance() || !player.getInventory().contains(new ItemStack(ModItems.HEART_OF_THE_FIRST_ARCANIST.get())) && !ModAdvancements.has(player, ModAdvancements.FIRST_ARCANIST)) return;
        magic.discoverAscendance();
        magic.discoverBeyond();
        player.displayClientMessage(Component.translatable("message.ancientarcana.ascendance_discovered").withStyle(ChatFormatting.GOLD), false);
        SpellFx.sound(player.serverLevel(), player.position(), SoundEvents.BOOK_PAGE_TURN, 1, 0.5f);
        SpellEngine.sync(player);
    }

    /** Having held the three Cores, whoever won them, is what opens the last chapter of the grimoire. */
    private static void discoverHearts(ServerPlayer player) {
        PlayerMagic magic = MagicCapability.get(player);
        if (magic.knowsBeyond()) return;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!CorePedestalBlockEntity.isCore(stack) || !magic.discoverHeart(ForgeRegistries.ITEMS.getKey(stack.getItem()).getPath())) continue;
            player.displayClientMessage(Component.translatable("message.ancientarcana.beyond_discovered").withStyle(ChatFormatting.LIGHT_PURPLE), false);
            SpellFx.sound(player.serverLevel(), player.position(), SoundEvents.BOOK_PAGE_TURN, 1, 0.7f);
            SpellEngine.sync(player);
            return;
        }
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        ArcanaCommand.register(event.getDispatcher());
    }

    // ------------------------------------------------------------------ interactions

    @SubscribeEvent
    public static void rightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (state.is(ModBlocks.ANCIENT_SCRIPTORIUM.get()) && state.getValue(ScriptoriumBlock.HAS_GRIMOIRE)) {
            // Sneaking with an item in hand normally skips the block; taking the book back must always work.
            event.setUseBlock(Event.Result.ALLOW);
            return;
        }
        if (state.is(BeyondBlocks.CONVERGENCE_ALTAR.get()) && event.getEntity().getMainHandItem().isEmpty()) {
            // Sneaking with an empty hand begins the ritual, whatever the other hand holds.
            event.setUseBlock(Event.Result.ALLOW);
            return;
        }
        if (offerCatalyst(event.getEntity(), event.getItemStack())) {
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void rightClickItem(PlayerInteractEvent.RightClickItem event) {
        // Some weapons take both hands.
        if (event.getHand() == InteractionHand.OFF_HAND && AbilityWeaponItem.isTwoHanded(event.getEntity().getMainHandItem())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
            return;
        }
        if (offerCatalyst(event.getEntity(), event.getItemStack())) {
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            event.setCanceled(true);
        }
    }

    /** Sneak + use a head to enable that creature for Raise Dead. */
    private static boolean offerCatalyst(Player player, ItemStack stack) {
        String kind = stack.is(Items.SKELETON_SKULL) ? RaiseDeadSpell.SKELETON : stack.is(Items.ZOMBIE_HEAD) ? RaiseDeadSpell.ZOMBIE : null;
        if (kind == null || !player.isSecondaryUseActive()) return false;
        PlayerMagic magic = MagicCapability.get(player);
        if (!magic.knows(Spells.get(AncientArcana.id("raise_dead"))) || magic.catalysts().contains(kind)) return false;
        if (player instanceof ServerPlayer serverPlayer) {
            magic.catalysts().add(kind);
            if (!player.getAbilities().instabuild) stack.shrink(1);
            player.displayClientMessage(Component.translatable("message.ancientarcana.catalyst." + kind), true);
            SpellFx.around(serverPlayer.serverLevel(), ParticleTypes.SOUL, player, 25, 0.05);
            SpellFx.sound(serverPlayer.serverLevel(), player.position(), SoundEvents.SOUL_ESCAPE, 3, 0.5f);
            SpellEngine.sync(serverPlayer);
        }
        return true;
    }
}
