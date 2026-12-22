package com.ancientarcana.block;

import com.ancientarcana.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Stores the inserted grimoire and, on clients, how it floats over the pedestal. */
public final class ScriptoriumBlockEntity extends BlockEntity {
    /** Readers farther than this are ignored. */
    private static final double READING_DISTANCE = 6;
    private ItemStack grimoire = ItemStack.EMPTY;
    private int bookAge;
    private float bookYaw, previousBookYaw;

    public ScriptoriumBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.SCRIPTORIUM_ENTITY.get(), pos, state);
    }

    public boolean hasGrimoire() { return !grimoire.isEmpty(); }

    public void insert(ItemStack stack) {
        grimoire = stack;
        setChanged();
    }

    public ItemStack remove() {
        ItemStack stack = grimoire;
        grimoire = ItemStack.EMPTY;
        setChanged();
        return stack;
    }

    // ------------------------------------------------------------------ animation, client only

    /** Turns the book smoothly to the nearest player, or slowly around when there is nobody to read it. */
    public static void animate(Level level, BlockPos pos, BlockState state, ScriptoriumBlockEntity table) {
        Vec3 center = ScriptoriumBlock.center(state, pos);
        Player reader = level.getNearestPlayer(center.x, center.y, center.z, READING_DISTANCE, false);
        table.previousBookYaw = table.bookYaw;
        if (reader == null) {
            table.bookYaw += 0.02f;
        } else {
            // The model is read from the north (-Z), so that side has to point at the reader.
            float wanted = (float) Mth.atan2(center.x - reader.getX(), center.z - reader.getZ());
            float turn = wrap(wanted - table.bookYaw);
            table.bookYaw += table.bookAge == 0 ? turn : turn * 0.25f;
            if (table.bookAge == 0) table.previousBookYaw = table.bookYaw;
        }
        table.bookAge++;
    }

    public float bookAge(float partialTick) { return bookAge + partialTick; }

    /** In radians, around the vertical axis. */
    public float bookYaw(float partialTick) { return Mth.lerp(partialTick, previousBookYaw, bookYaw); }

    private static float wrap(float radians) { return radians - Mth.TWO_PI * Math.round(radians / Mth.TWO_PI); }

    /** The book floats above the block and between its halves. */
    @Override public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(1); }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!grimoire.isEmpty()) tag.put("Grimoire", grimoire.save(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        grimoire = tag.contains("Grimoire") ? ItemStack.of(tag.getCompound("Grimoire")) : ItemStack.EMPTY;
    }
}
