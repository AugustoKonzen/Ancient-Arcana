package com.ancientarcana.block;

import com.ancientarcana.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Stores the inserted grimoire. */
public final class ScriptoriumBlockEntity extends BlockEntity {
    private ItemStack grimoire = ItemStack.EMPTY;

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
