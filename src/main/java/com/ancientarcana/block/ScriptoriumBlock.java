package com.ancientarcana.block;

import com.ancientarcana.network.Network;
import com.ancientarcana.network.OpenScriptoriumPacket;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

public final class ScriptoriumBlock extends BaseEntityBlock {
    public static final BooleanProperty HAS_GRIMOIRE = BooleanProperty.create("has_grimoire");
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape SHAPE = Shapes.or(box(0, 11, 0, 16, 14, 16), box(1, 0, 1, 15, 11, 15));

    public ScriptoriumBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HAS_GRIMOIRE, false).setValue(FACING, Direction.NORTH));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND && state.getValue(HAS_GRIMOIRE)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        boolean hasBook = state.getValue(HAS_GRIMOIRE);
        boolean insert = !hasBook && held.is(ModItems.ANCIENT_GRIMOIRE.get());
        // Let the off hand try to insert the book before complaining that it is missing.
        if (!hasBook && !insert && hand == InteractionHand.MAIN_HAND && player.getOffhandItem().is(ModItems.ANCIENT_GRIMOIRE.get())) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof ScriptoriumBlockEntity table)) return InteractionResult.PASS;

        if (insert) {
            table.insert(held.split(1));
            level.setBlockAndUpdate(pos, state.setValue(HAS_GRIMOIRE, true));
            level.playSound(null, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1, 0.8f);
        } else if (!hasBook) {
            player.displayClientMessage(Component.translatable("message.ancientarcana.needs_grimoire"), true);
        } else if (player.isSecondaryUseActive()) {
            ItemStack book = table.remove();
            level.setBlockAndUpdate(pos, state.setValue(HAS_GRIMOIRE, false));
            if (!player.addItem(book)) player.drop(book, false);
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1, 0.7f);
        } else if (player instanceof ServerPlayer serverPlayer) {
            Network.toPlayer(serverPlayer, new OpenScriptoriumPacket(pos));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ScriptoriumBlockEntity table && table.hasGrimoire()) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, table.remove());
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(HAS_GRIMOIRE)) return;
        for (int i = 0; i < 2; i++) {
            level.addParticle(ModParticles.GLYPH.get(), pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 1.0,
                    pos.getZ() + 0.2 + random.nextDouble() * 0.6, (random.nextDouble() - 0.5) * 0.02, 0.02 + random.nextDouble() * 0.02, (random.nextDouble() - 0.5) * 0.02);
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(HAS_GRIMOIRE, FACING); }
    @Override public BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override public BlockState mirror(BlockState state, Mirror mirror) { return state.setValue(FACING, mirror.mirror(state.getValue(FACING))); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) { return false; }
    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ScriptoriumBlockEntity(pos, state); }
}
