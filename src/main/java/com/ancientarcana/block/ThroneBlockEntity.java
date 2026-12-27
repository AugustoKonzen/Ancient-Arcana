package com.ancientarcana.block;

import com.ancientarcana.registry.CitadelBlocks;
import com.ancientarcana.worldgen.CitadelData;
import com.ancientarcana.worldgen.CitadelLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** Carries the plan of its citadel until {@link CitadelData} has written it down. The thrones placed by players carry nothing, and neither do their items. */
public final class ThroneBlockEntity extends BlockEntity {
    @Nullable private CitadelLayout layout;

    public ThroneBlockEntity(BlockPos pos, BlockState state) { super(CitadelBlocks.THRONE_ENTITY.get(), pos, state); }

    public void link(CitadelLayout layout) {
        this.layout = layout;
        setChanged();
        register();
    }

    private void register() {
        if (layout != null && level instanceof ServerLevel server) CitadelData.get(server).register(layout);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        register();
    }

    /** It could be copied with the block, and another citadel would answer to it. */
    @Override public boolean onlyOpCanSetNbt() { return true; }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (layout != null) tag.put("Citadel", layout.save());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        layout = tag.contains("Citadel") ? CitadelLayout.load(tag.getCompound("Citadel")) : null;
    }
}
