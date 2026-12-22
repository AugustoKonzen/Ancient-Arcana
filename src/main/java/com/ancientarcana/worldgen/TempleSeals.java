package com.ancientarcana.worldgen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.BrazierBlock;
import com.ancientarcana.block.SealBlock;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Links the five seals of a temple to the gate of its lowest chamber. The blocks themselves are the only state. */
public final class TempleSeals {
    public static final ResourceKey<Structure> TEMPLE = ResourceKey.create(Registries.STRUCTURE, AncientArcana.id("elemental_temple"));

    private TempleSeals() {}

    /** Whether this is the center of the chamber of a temple. */
    public static boolean isThrone(ServerLevel level, BlockPos pos) {
        for (StructurePiece piece : level.structureManager().getStructureWithPieceAt(pos, TEMPLE).getPieces()) {
            if (piece instanceof ElementalTemplePiece temple) return temple.layout().throne().equals(pos);
        }
        return false;
    }

    /** A seal changed. Seals placed elsewhere by players do nothing. */
    public static void update(ServerLevel level, BlockPos seal, @Nullable Player player) {
        for (StructurePiece piece : level.structureManager().getStructureWithPieceAt(seal, TEMPLE).getPieces()) {
            if (!(piece instanceof ElementalTemplePiece temple)) continue;
            update(level, temple.layout(), player);
            return;
        }
    }

    /** Lights the symbols of the released seals and opens the gate when all of them are. */
    public static void update(ServerLevel level, TempleLayout layout, @Nullable Player player) {
        int released = 0;
        for (Affinity affinity : Affinity.values()) {
            BlockState state = level.getBlockState(layout.seal(affinity));
            // A seal that is gone holds nothing.
            if (state.getBlock() instanceof SealBlock && !state.getValue(SealBlock.ACTIVE)) continue;
            released++;
            BlockPos symbol = layout.symbol(affinity);
            if (level.getBlockState(symbol).isAir()) level.setBlockAndUpdate(symbol, ModBlocks.ELEMENTAL_BRAZIER.get().defaultBlockState().setValue(BrazierBlock.AFFINITY, affinity));
        }
        int total = Affinity.values().length;
        if (released == total) openGate(level, layout);
        if (player != null) {
            player.displayClientMessage((released == total ? Component.translatable("message.ancientarcana.seals_open")
                    : Component.translatable("message.ancientarcana.seals", released, total)).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
    }

    private static void openGate(ServerLevel level, TempleLayout layout) {
        BlockState stone = ModBlocks.PRIMORDIAL_STONE.get().defaultBlockState();
        boolean opened = false;
        for (BlockPos pos : layout.gate()) {
            // Whatever players have built there since stays.
            if (!level.getBlockState(pos).is(stone.getBlock())) continue;
            opened = true;
            boolean step = pos.getZ() == layout.hall().getZ() - 2;
            level.setBlockAndUpdate(pos, step ? Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH) : Blocks.AIR.defaultBlockState());
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, stone), pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 15, 0.3, 0.2, 0.3, 0.1);
        }
        if (opened) SpellFx.sound(level, Vec3.atCenterOf(layout.hall()), SoundEvents.END_PORTAL_SPAWN, 1, 0.7f);
    }
}
