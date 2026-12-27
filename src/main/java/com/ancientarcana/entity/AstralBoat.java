package com.ancientarcana.entity;

import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModItems;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

/** Boat of Astral Wood. The game keeps its own woods in an enum, so ours are entities of their own. */
public final class AstralBoat extends Boat {
    public AstralBoat(EntityType<? extends Boat> type, Level level) { super(type, level); }

    @Override public Item getDropItem() { return ModItems.ASTRAL_BOAT.get(); }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }

    public static final class WithChest extends ChestBoat {
        public WithChest(EntityType<? extends Boat> type, Level level) { super(type, level); }

        @Override public Item getDropItem() { return ModItems.ASTRAL_CHEST_BOAT.get(); }
        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    }

    public static Boat create(Level level, boolean chest, double x, double y, double z) {
        Boat boat = chest ? new WithChest(ModEntities.ASTRAL_CHEST_BOAT.get(), level) : new AstralBoat(ModEntities.ASTRAL_BOAT.get(), level);
        boat.setPos(x, y, z);
        boat.xo = x;
        boat.yo = y;
        boat.zo = z;
        return boat;
    }
}
