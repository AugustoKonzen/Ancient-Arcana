package com.ancientarcana.registry;

import com.ancientarcana.block.ThroneBlock;
import com.ancientarcana.block.ThroneBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Blocks of the Arcane Citadel. All of them can be mined and blown up; most of the building is made of those of the Beyond. */
public final class CitadelBlocks {
    /** In the order of the creative tab. */
    static final List<RegistryObject<? extends Block>> WITH_ITEM = new ArrayList<>();

    public static final RegistryObject<Block> CITADEL_STONE = add("citadel_stone", () -> new Block(rock()));
    public static final RegistryObject<Block> CITADEL_BRICKS = add("citadel_bricks", () -> new Block(rock()));
    public static final RegistryObject<Block> CRACKED_CITADEL_BRICKS = add("cracked_citadel_bricks", () -> new Block(rock()));
    public static final RegistryObject<Block> CHISELED_CITADEL_BRICKS = add("chiseled_citadel_bricks", () -> new Block(rock()));
    public static final RegistryObject<StairBlock> CITADEL_BRICK_STAIRS = add("citadel_brick_stairs", () -> new StairBlock(() -> CITADEL_BRICKS.get().defaultBlockState(), rock()));
    public static final RegistryObject<SlabBlock> CITADEL_BRICK_SLAB = add("citadel_brick_slab", () -> new SlabBlock(rock()));
    public static final RegistryObject<WallBlock> CITADEL_BRICK_WALL = add("citadel_brick_wall", () -> new WallBlock(rock().forceSolidOn()));
    public static final RegistryObject<Block> TRIUNE_RUNE = add("triune_rune", () -> new Block(rock().lightLevel(state -> 10)));
    public static final RegistryObject<RotatedPillarBlock> ARCANE_SPIRE = add("arcane_spire", () -> new RotatedPillarBlock(rock().lightLevel(state -> 6)));
    /** Can be mined with anything, and is never lost that way. */
    public static final RegistryObject<ThroneBlock> THRONE_OF_CONVERGENCE = add("throne_of_convergence",
            () -> new ThroneBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).sound(SoundType.NETHERITE_BLOCK).strength(5, 1200).noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(state -> 9)));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<ThroneBlockEntity>> THRONE_ENTITY = ModBlocks.BLOCK_ENTITIES.register("throne_of_convergence",
            () -> BlockEntityType.Builder.of(ThroneBlockEntity::new, THRONE_OF_CONVERGENCE.get()).build(null));

    private CitadelBlocks() {}

    private static <T extends Block> RegistryObject<T> add(String name, Supplier<T> block) {
        RegistryObject<T> object = ModBlocks.BLOCKS.register(name, block);
        WITH_ITEM.add(object);
        return object;
    }

    private static BlockBehaviour.Properties rock() { return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).requiresCorrectToolForDrops().strength(5, 15).sound(SoundType.DEEPSLATE_BRICKS); }
}
