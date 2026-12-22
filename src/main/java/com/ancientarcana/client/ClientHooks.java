package com.ancientarcana.client;

import com.ancientarcana.client.screen.GrimoireScreen;
import com.ancientarcana.client.screen.ScriptoriumScreen;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.PlayerMagic;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** Entry points called by common code; only ever loaded on the physical client. */
public final class ClientHooks {
    /** Entity id -> game time until which the player is a shadow. */
    private static final Map<Integer, Long> SHADOWS = new HashMap<>();

    private ClientHooks() {}

    public static void openGrimoire() {
        Minecraft.getInstance().setScreen(new GrimoireScreen());
    }

    public static void openScriptorium(BlockPos pos) {
        Minecraft.getInstance().setScreen(new ScriptoriumScreen(pos));
    }

    public static void receiveMagic(CompoundTag data) {
        var player = Minecraft.getInstance().player;
        if (player != null) MagicCapability.get(player).load(data);
    }

    public static void receiveMana(double mana, double progression) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        PlayerMagic magic = MagicCapability.get(player);
        magic.setMana(mana);
        magic.setProgression(progression);
    }

    public static void receiveLaunch(Vec3 velocity, boolean verticalOnly) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        Vec3 now = player.getDeltaMovement();
        player.setOnGround(false);
        player.setDeltaMovement(verticalOnly ? new Vec3(now.x, velocity.y, now.z) : velocity);
    }

    public static void receiveShadow(int entityId, int ticks) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        SHADOWS.values().removeIf(until -> until < level.getGameTime());
        SHADOWS.put(entityId, level.getGameTime() + ticks);
    }

    public static boolean isShadow(int entityId) {
        var level = Minecraft.getInstance().level;
        Long until = SHADOWS.get(entityId);
        return level != null && until != null && until >= level.getGameTime() && until - level.getGameTime() < 1200;
    }
}
