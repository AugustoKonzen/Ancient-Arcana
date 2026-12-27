package com.ancientarcana.beyond;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Something that holds one item for the ritual. The game saves chunks and {@link RiftData} at different moments, so each item placed here
 * gets an identifier: whichever of the two is older after a crash, comparing it with the payments already made tells if the item is still there.
 */
public abstract class OfferingBlockEntity extends BlockEntity {
    private static final long IDLE = Long.MIN_VALUE;

    private final String key;
    private ItemStack item = ItemStack.EMPTY;
    /** What was given to a ritual, until something else takes its place. */
    private ItemStack spent = ItemStack.EMPTY;
    @Nullable private UUID deposit;
    /** Game time at which the ritual under way began. Only for display; {@link RiftData} is what counts. */
    private long ritualStart = IDLE;

    OfferingBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, String key) {
        super(type, pos, state);
        this.key = key;
    }

    /** Whether this item may be placed here. */
    public abstract boolean accepts(ItemStack stack);

    public ItemStack item() { return item; }
    @Nullable public UUID deposit() { return deposit; }

    public void insert(ItemStack stack) {
        item = stack;
        spent = ItemStack.EMPTY;
        deposit = UUID.randomUUID();
        changed();
    }

    public ItemStack remove() {
        ItemStack stack = item;
        item = ItemStack.EMPTY;
        deposit = null;
        changed();
        return stack;
    }

    /** Gives the item to the ritual. */
    void pay() {
        spent = item;
        item = ItemStack.EMPTY;
        changed();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) reconcile(deposit != null && RiftData.get(server.getServer()).isPaid(deposit));
    }

    private void reconcile(boolean paid) {
        if (paid && !item.isEmpty()) pay();
        else if (!paid && !spent.isEmpty()) {
            item = spent;
            spent = ItemStack.EMPTY;
            changed();
        }
    }

    // ------------------------------------------------------------------ display

    /** @return how long the ritual has been going on, or -1 */
    public float ritualTime(float partialTick) { return level == null || ritualStart == IDLE ? -1 : Math.max(0, level.getGameTime() - ritualStart + partialTick); }

    /** @param ticks how long the ritual has been going on, or -1. Clients count by themselves, so they are only told when that is not enough. */
    void showRitual(int ticks) {
        long start = ticks < 0 || level == null ? IDLE : level.getGameTime() - ticks;
        if (start == ritualStart || start != IDLE && ritualStart != IDLE && Math.abs(start - ritualStart) <= 2) return;
        ritualStart = start;
        sync();
    }

    final void changed() {
        setChanged();
        sync();
    }

    final void sync() { if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS); }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!item.isEmpty()) tag.put(key, item.save(new CompoundTag()));
        if (!spent.isEmpty()) tag.put("Spent", spent.save(new CompoundTag()));
        if (deposit != null) tag.putUUID("Deposit", deposit);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        item = ItemStack.of(tag.getCompound(key));
        spent = ItemStack.of(tag.getCompound("Spent"));
        deposit = tag.hasUUID("Deposit") ? tag.getUUID("Deposit") : null;
        ritualStart = tag.contains("Ritual") ? tag.getLong("Ritual") : IDLE;
    }

    /** Clients only need what they can see. */
    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        if (!item.isEmpty()) tag.put(key, item.save(new CompoundTag()));
        if (ritualStart != IDLE) tag.putLong("Ritual", ritualStart);
        return tag;
    }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    // An empty tag means "no data" to the game, which would leave the last item on screen.
    @Override public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) { load(packet.getTag() == null ? new CompoundTag() : packet.getTag()); }
}
