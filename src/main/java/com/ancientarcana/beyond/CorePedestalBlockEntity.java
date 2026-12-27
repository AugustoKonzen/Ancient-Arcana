package com.ancientarcana.beyond;

import com.ancientarcana.registry.BeyondBlocks;
import com.ancientarcana.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** The Core on a pedestal. */
public final class CorePedestalBlockEntity extends OfferingBlockEntity {
    public CorePedestalBlockEntity(BlockPos pos, BlockState state) { super(BeyondBlocks.PEDESTAL_ENTITY.get(), pos, state, "Core"); }

    public static boolean isCore(ItemStack stack) { return stack.is(ModItems.PRIMORDIAL_CORE.get()) || stack.is(ModItems.RADIANT_CORE.get()) || stack.is(ModItems.SOUL_CORE.get()); }

    /** Of the Core: 0 for Elemental, 1 for Light and 2 for Darkness. */
    public static int school(ItemStack core) { return core.is(ModItems.RADIANT_CORE.get()) ? 1 : core.is(ModItems.SOUL_CORE.get()) ? 2 : 0; }

    @Override public boolean accepts(ItemStack stack) { return isCore(stack); }
    @Override public AABB getRenderBoundingBox() { return new AABB(worldPosition).expandTowards(0, 2, 0); }
}
