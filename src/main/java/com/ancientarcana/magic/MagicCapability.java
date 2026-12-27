package com.ancientarcana.magic;

import com.ancientarcana.AncientArcana;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;

import javax.annotation.Nullable;

public final class MagicCapability {
    public static final Capability<PlayerMagic> MAGIC = CapabilityManager.get(new CapabilityToken<>() {});
    public static final ResourceLocation KEY = AncientArcana.id("player_magic");

    private MagicCapability() {}

    /** Magic state of the player; a detached default is returned while the capability is invalid (e.g. dead player). */
    public static PlayerMagic get(Player player) {
        return player.getCapability(MAGIC).orElseGet(PlayerMagic::new);
    }

    public static final class Provider implements ICapabilitySerializable<CompoundTag> {
        private final PlayerMagic magic = new PlayerMagic();
        private LazyOptional<PlayerMagic> optional = LazyOptional.of(() -> magic);

        @Override
        public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
            // Changing dimension invalidates the player and then brings it back; an invalid optional would never be valid again.
            if (!optional.isPresent()) optional = LazyOptional.of(() -> magic);
            return MAGIC.orEmpty(cap, optional);
        }

        @Override public CompoundTag serializeNBT() { return magic.save(); }
        @Override public void deserializeNBT(CompoundTag tag) { magic.load(tag); }
        public void invalidate() { optional.invalidate(); }
    }
}
