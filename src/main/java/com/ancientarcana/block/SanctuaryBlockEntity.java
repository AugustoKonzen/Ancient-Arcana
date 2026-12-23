package com.ancientarcana.block;

import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.worldgen.SanctuaryData;
import com.ancientarcana.worldgen.SanctuaryLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/**
 * Bell and altar generated with a sanctuary carry its layout until it is written down in {@link SanctuaryData}, which knows
 * them by their position from then on. Those placed by players carry nothing.
 */
public final class SanctuaryBlockEntity extends BlockEntity {
    @Nullable private SanctuaryLayout layout;

    public SanctuaryBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.SANCTUARY_ENTITY.get(), pos, state); }

    public void link(SanctuaryLayout layout) {
        this.layout = layout;
        setChanged();
        register();
    }

    private void register() {
        if (layout != null && level instanceof ServerLevel server) SanctuaryData.get(server).register(layout);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        register();
    }

    public static void tickAltar(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, SanctuaryBlockEntity altar) {
        if (level instanceof ServerLevel server) SanctuaryData.get(server).tickAltar(server, pos);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (layout != null) tag.put("Sanctuary", layout.save());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        layout = tag.contains("Sanctuary") ? SanctuaryLayout.load(tag.getCompound("Sanctuary")) : null;
    }
}
