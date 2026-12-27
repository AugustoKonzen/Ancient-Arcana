package com.ancientarcana.beyond;

import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;

import javax.annotation.Nullable;

/** Fertile: a hoe makes ordinary farmland out of it. */
public class AstralSoilBlock extends Block {
    public AstralSoilBlock(Properties properties) { super(properties); }

    @Nullable
    @Override
    public BlockState getToolModifiedState(BlockState state, UseOnContext context, ToolAction action, boolean simulate) {
        if (action == ToolActions.HOE_TILL && context.getLevel().getBlockState(context.getClickedPos().above()).isAir()) return Blocks.FARMLAND.defaultBlockState();
        return super.getToolModifiedState(state, context, action, simulate);
    }
}
