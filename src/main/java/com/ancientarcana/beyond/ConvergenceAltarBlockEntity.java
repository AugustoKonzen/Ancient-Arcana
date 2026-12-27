package com.ancientarcana.beyond;

import com.ancientarcana.registry.BeyondBlocks;
import com.ancientarcana.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** The Arcane Catalyst on the altar, and what clients need to draw the ritual and the rift above it. */
public final class ConvergenceAltarBlockEntity extends OfferingBlockEntity {
    /** Whether a rift without a frame is open here. */
    private boolean rift;
    /** To which side the circle around it is turned, once there is something to show. */
    private Direction orientation = Direction.NORTH;

    public ConvergenceAltarBlockEntity(BlockPos pos, BlockState state) { super(BeyondBlocks.ALTAR_ENTITY.get(), pos, state, "Catalyst"); }

    @Override public boolean accepts(ItemStack stack) { return stack.is(ModItems.ARCANE_CATALYST.get()); }

    public boolean hasRift() { return rift; }

    public Direction orientation() { return orientation; }

    void showRift(boolean open, Direction facing) {
        if (rift == open && orientation == facing) return;
        rift = open;
        orientation = facing;
        sync();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        RiftData.Endpoint end = openRift();
        // Players may have been sent this chunk already.
        if (end != null) showRift(true, end.facing);
    }

    /** What {@link RiftData} knows of a rift here, which is what counts. */
    private RiftData.Endpoint openRift() { return level instanceof ServerLevel server ? RiftData.get(server.getServer()).framelessRift(server, worldPosition) : null; }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        rift = tag.getBoolean("Rift");
        orientation = Direction.from2DDataValue(tag.getInt("Orientation"));
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        // A chunk may be sent before anything in it was told that it is loaded.
        RiftData.Endpoint end = openRift();
        if (end != null) tag.putBoolean("Rift", true);
        tag.putInt("Orientation", (end == null ? orientation : end.facing).get2DDataValue());
        return tag;
    }

    @Override public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(4, 0, 4).expandTowards(0, 6, 0); }
}
