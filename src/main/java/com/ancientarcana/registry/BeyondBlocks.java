package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.beyond.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.HangingSignBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.grower.AbstractTreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Blocks of The Arcane Beyond and of the ritual that opens it. */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BeyondBlocks {
    /** Those with a plain block item, in the order of the creative tab. */
    static final List<RegistryObject<? extends Block>> WITH_ITEM = new ArrayList<>();

    // --- ritual

    public static final RegistryObject<ConvergenceAltarBlock> CONVERGENCE_ALTAR = add("convergence_altar",
            () -> new ConvergenceAltarBlock(rock(MapColor.COLOR_BLACK, 5, 30).noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(state -> 7)));
    public static final RegistryObject<CorePedestalBlock> CORE_PEDESTAL = add("core_pedestal",
            () -> new CorePedestalBlock(rock(MapColor.COLOR_BLACK, 3, 9).noOcclusion().pushReaction(PushReaction.BLOCK)));
    public static final RegistryObject<ConvergenceStoneBlock> CONVERGENCE_STONE = add("convergence_stone",
            () -> new ConvergenceStoneBlock(rock(MapColor.COLOR_BLACK, 4, 15).pushReaction(PushReaction.BLOCK)));
    public static final RegistryObject<ConvergenceParts.Bricks> CONVERGENCE_BRICKS = add("convergence_bricks", () -> new ConvergenceParts.Bricks(rock(MapColor.COLOR_BLACK, 4, 15)));
    public static final RegistryObject<ConvergenceParts.Rune> CONVERGENCE_RUNE = add("convergence_rune",
            () -> new ConvergenceParts.Rune(rock(MapColor.COLOR_BLACK, 4, 15).lightLevel(state -> state.getValue(ConvergenceParts.Rune.LIT) ? 11 : 0)));
    public static final RegistryObject<ConvergenceParts.Pillar> CONVERGENCE_PILLAR = add("convergence_pillar", () -> new ConvergenceParts.Pillar(rock(MapColor.COLOR_BLACK, 4, 15)));
    public static final RegistryObject<ConvergenceParts.Slab> CONVERGENCE_SLAB = add("convergence_slab", () -> new ConvergenceParts.Slab(rock(MapColor.COLOR_BLACK, 4, 15)));
    /** Has no item: it only exists while a portal is open. */
    public static final RegistryObject<ArcaneRiftBlock> ARCANE_RIFT = ModBlocks.BLOCKS.register("arcane_rift",
            () -> new ArcaneRiftBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).noCollission().forceSolidOn().randomTicks().strength(-1, 3600000).noLootTable()
                    .sound(SoundType.GLASS).lightLevel(state -> 12).pushReaction(PushReaction.BLOCK)));

    // --- stone

    public static final RegistryObject<Block> ARCANE_STONE = rock("arcane_stone", 3, 9);
    public static final RegistryObject<Block> ARCANE_STONE_BRICKS = rock("arcane_stone_bricks", 3, 9);
    public static final RegistryObject<Block> CRACKED_ARCANE_STONE_BRICKS = rock("cracked_arcane_stone_bricks", 3, 9);
    public static final RegistryObject<Block> CHISELED_ARCANE_STONE_BRICKS = rock("chiseled_arcane_stone_bricks", 3, 9);
    public static final RegistryObject<Block> POLISHED_ARCANE_STONE = rock("polished_arcane_stone", 3, 9);
    public static final RegistryObject<Block> VOIDSTONE = add("voidstone", () -> new Block(rock(MapColor.COLOR_PURPLE, 4, 12).sound(SoundType.DEEPSLATE)));
    public static final RegistryObject<Block> VOIDSTONE_BRICKS = add("voidstone_bricks", () -> new Block(rock(MapColor.COLOR_PURPLE, 4, 12).sound(SoundType.DEEPSLATE_BRICKS)));

    static {
        variants("arcane_stone_brick", ARCANE_STONE_BRICKS, true);
        variants("polished_arcane_stone", POLISHED_ARCANE_STONE, false);
        variants("voidstone_brick", VOIDSTONE_BRICKS, true);
    }

    // --- ground and plants

    public static final RegistryObject<Block> ASTRAL_SOIL = add("astral_soil", () -> new AstralSoilBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BLUE).strength(0.6f).sound(SoundType.GRAVEL)));
    public static final RegistryObject<ArcaneGrassBlock> ARCANE_GRASS_BLOCK = add("arcane_grass_block",
            () -> new ArcaneGrassBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WARPED_NYLIUM).strength(0.6f).sound(SoundType.GRASS).randomTicks().lightLevel(state -> 2)));
    public static final RegistryObject<FlowerBlock> STARBLOOM = add("starbloom",
            () -> new FlowerBlock(() -> MobEffects.GLOWING, 8, BlockBehaviour.Properties.copy(Blocks.DANDELION).mapColor(MapColor.GOLD).lightLevel(state -> 5)));
    public static final RegistryObject<TwilightFernBlock> TWILIGHT_FERN = add("twilight_fern", () -> new TwilightFernBlock(BlockBehaviour.Properties.copy(Blocks.FERN).mapColor(MapColor.COLOR_PURPLE)));
    public static final RegistryObject<Block> ARCANE_CRYSTAL_BLOCK = add("arcane_crystal_block", () -> new HalfTransparentBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE)
            .requiresCorrectToolForDrops().strength(2, 5).sound(SoundType.AMETHYST).noOcclusion().isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).lightLevel(state -> 10)));
    public static final RegistryObject<AmethystClusterBlock> ARCANE_CRYSTAL_CLUSTER = add("arcane_crystal_cluster",
            () -> new AmethystClusterBlock(13, 3, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).forceSolidOn().noOcclusion().strength(1.5f, 3).sound(SoundType.AMETHYST_CLUSTER)
                    .lightLevel(state -> 8).pushReaction(PushReaction.DESTROY)));

    // --- ores

    public static final RegistryObject<Block> ARCANIUM_ORE = add("arcanium_ore", () -> new DropExperienceBlock(rock(MapColor.TERRACOTTA_BLUE, 4, 12), UniformInt.of(1, 3)));
    public static final RegistryObject<Block> AETHERIUM_ORE = add("aetherium_ore", () -> new DropExperienceBlock(rock(MapColor.COLOR_PURPLE, 5, 15).sound(SoundType.DEEPSLATE), UniformInt.of(3, 7)));
    public static final RegistryObject<Block> RAW_ARCANIUM_BLOCK = add("raw_arcanium_block", () -> new Block(rock(MapColor.COLOR_LIGHT_BLUE, 5, 12)));
    public static final RegistryObject<Block> ARCANIUM_BLOCK = add("arcanium_block", () -> new Block(rock(MapColor.COLOR_LIGHT_BLUE, 5, 12).sound(SoundType.METAL)));
    public static final RegistryObject<Block> RAW_AETHERIUM_BLOCK = add("raw_aetherium_block", () -> new Block(rock(MapColor.COLOR_MAGENTA, 6, 15)));
    public static final RegistryObject<Block> AETHERIUM_BLOCK = add("aetherium_block", () -> new Block(rock(MapColor.COLOR_MAGENTA, 6, 15).sound(SoundType.METAL)));

    // --- wood

    public static final BlockSetType ASTRAL_SET = BlockSetType.register(new BlockSetType("ancientarcana:astral"));
    public static final WoodType ASTRAL = WoodType.register(new WoodType("ancientarcana:astral", ASTRAL_SET));
    public static final ResourceKey<ConfiguredFeature<?, ?>> ASTRAL_TREE = ResourceKey.create(Registries.CONFIGURED_FEATURE, AncientArcana.id("astral_tree"));

    public static final RegistryObject<Block> STRIPPED_ASTRAL_LOG = add("stripped_astral_log", () -> new RotatedPillarBlock(wood(Blocks.STRIPPED_OAK_LOG)));
    public static final RegistryObject<Block> STRIPPED_ASTRAL_WOOD = add("stripped_astral_wood", () -> new RotatedPillarBlock(wood(Blocks.STRIPPED_OAK_WOOD)));
    public static final RegistryObject<Block> ASTRAL_LOG = add("astral_log", () -> new BarkBlock(STRIPPED_ASTRAL_LOG, wood(Blocks.OAK_LOG)));
    public static final RegistryObject<Block> ASTRAL_WOOD = add("astral_wood", () -> new BarkBlock(STRIPPED_ASTRAL_WOOD, wood(Blocks.OAK_WOOD)));
    public static final RegistryObject<Block> ASTRAL_PLANKS = add("astral_planks", () -> new Block(wood(Blocks.OAK_PLANKS)));
    public static final RegistryObject<StairBlock> ASTRAL_STAIRS = add("astral_stairs", () -> new StairBlock(() -> ASTRAL_PLANKS.get().defaultBlockState(), wood(Blocks.OAK_STAIRS)));
    public static final RegistryObject<SlabBlock> ASTRAL_SLAB = add("astral_slab", () -> new SlabBlock(wood(Blocks.OAK_SLAB)));
    public static final RegistryObject<FenceBlock> ASTRAL_FENCE = add("astral_fence", () -> new FenceBlock(wood(Blocks.OAK_FENCE)));
    public static final RegistryObject<FenceGateBlock> ASTRAL_FENCE_GATE = add("astral_fence_gate", () -> new FenceGateBlock(wood(Blocks.OAK_FENCE_GATE), ASTRAL));
    public static final RegistryObject<TrapDoorBlock> ASTRAL_TRAPDOOR = add("astral_trapdoor", () -> new TrapDoorBlock(wood(Blocks.OAK_TRAPDOOR), ASTRAL_SET));
    public static final RegistryObject<ButtonBlock> ASTRAL_BUTTON = add("astral_button", () -> new ButtonBlock(wood(Blocks.OAK_BUTTON), ASTRAL_SET, 30, true));
    public static final RegistryObject<PressurePlateBlock> ASTRAL_PRESSURE_PLATE = add("astral_pressure_plate",
            () -> new PressurePlateBlock(PressurePlateBlock.Sensitivity.EVERYTHING, wood(Blocks.OAK_PRESSURE_PLATE), ASTRAL_SET));
    public static final RegistryObject<LeavesBlock> ASTRAL_LEAVES = add("astral_leaves", () -> new LeavesBlock(BlockBehaviour.Properties.copy(Blocks.OAK_LEAVES).mapColor(MapColor.COLOR_BLUE).lightLevel(state -> 4)));
    public static final RegistryObject<SaplingBlock> ASTRAL_SAPLING = add("astral_sapling", () -> new SaplingBlock(new AbstractTreeGrower() {
        @Override protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredFeature(RandomSource random, boolean flowers) { return ASTRAL_TREE; }
    }, BlockBehaviour.Properties.copy(Blocks.OAK_SAPLING).mapColor(MapColor.COLOR_BLUE)));

    // These have items of their own
    public static final RegistryObject<DoorBlock> ASTRAL_DOOR = ModBlocks.BLOCKS.register("astral_door", () -> new DoorBlock(wood(Blocks.OAK_DOOR), ASTRAL_SET));
    public static final RegistryObject<StandingSignBlock> ASTRAL_SIGN = ModBlocks.BLOCKS.register("astral_sign", () -> new StandingSignBlock(wood(Blocks.OAK_SIGN), ASTRAL) {
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return sign(pos, state); }
    });
    public static final RegistryObject<WallSignBlock> ASTRAL_WALL_SIGN = ModBlocks.BLOCKS.register("astral_wall_sign", () -> new WallSignBlock(wood(Blocks.OAK_SIGN).lootFrom(ASTRAL_SIGN), ASTRAL) {
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return sign(pos, state); }
    });
    public static final RegistryObject<CeilingHangingSignBlock> ASTRAL_HANGING_SIGN = ModBlocks.BLOCKS.register("astral_hanging_sign", () -> new CeilingHangingSignBlock(wood(Blocks.OAK_HANGING_SIGN), ASTRAL) {
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return hangingSign(pos, state); }
    });
    public static final RegistryObject<WallHangingSignBlock> ASTRAL_WALL_HANGING_SIGN = ModBlocks.BLOCKS.register("astral_wall_hanging_sign",
            () -> new WallHangingSignBlock(wood(Blocks.OAK_HANGING_SIGN).lootFrom(ASTRAL_HANGING_SIGN), ASTRAL) {
                @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return hangingSign(pos, state); }
            });

    // --- block entities

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<CorePedestalBlockEntity>> PEDESTAL_ENTITY = ModBlocks.BLOCK_ENTITIES.register("core_pedestal",
            () -> BlockEntityType.Builder.of(CorePedestalBlockEntity::new, CORE_PEDESTAL.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<ConvergenceAltarBlockEntity>> ALTAR_ENTITY = ModBlocks.BLOCK_ENTITIES.register("convergence_altar",
            () -> BlockEntityType.Builder.of(ConvergenceAltarBlockEntity::new, CONVERGENCE_ALTAR.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<SignBlockEntity>> SIGN_ENTITY = ModBlocks.BLOCK_ENTITIES.register("sign",
            () -> BlockEntityType.Builder.of(BeyondBlocks::sign, ASTRAL_SIGN.get(), ASTRAL_WALL_SIGN.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<HangingSignBlockEntity>> HANGING_SIGN_ENTITY = ModBlocks.BLOCK_ENTITIES.register("hanging_sign",
            () -> BlockEntityType.Builder.of(BeyondBlocks::hangingSign, ASTRAL_HANGING_SIGN.get(), ASTRAL_WALL_HANGING_SIGN.get()).build(null));

    private static SignBlockEntity sign(BlockPos pos, BlockState state) { return new SignBlockEntity(SIGN_ENTITY.get(), pos, state); }

    private static HangingSignBlockEntity hangingSign(BlockPos pos, BlockState state) {
        return new HangingSignBlockEntity(pos, state) {
            @Override public BlockEntityType<?> getType() { return HANGING_SIGN_ENTITY.get(); }
        };
    }

    private BeyondBlocks() {}

    // ------------------------------------------------------------------ helpers

    private static <T extends Block> RegistryObject<T> add(String name, Supplier<T> block) {
        RegistryObject<T> object = ModBlocks.BLOCKS.register(name, block);
        WITH_ITEM.add(object);
        return object;
    }

    private static BlockBehaviour.Properties rock(MapColor color, float hardness, float resistance) {
        return BlockBehaviour.Properties.of().mapColor(color).requiresCorrectToolForDrops().strength(hardness, resistance).sound(SoundType.STONE);
    }

    private static RegistryObject<Block> rock(String name, float hardness, float resistance) { return add(name, () -> new Block(rock(MapColor.TERRACOTTA_BLUE, hardness, resistance))); }

    private static BlockBehaviour.Properties wood(Block like) { return BlockBehaviour.Properties.copy(like).mapColor(MapColor.TERRACOTTA_PURPLE).sound(SoundType.WOOD); }

    private static void variants(String prefix, RegistryObject<Block> full, boolean wall) {
        add(prefix + "_stairs", () -> new StairBlock(() -> full.get().defaultBlockState(), BlockBehaviour.Properties.copy(full.get())));
        add(prefix + "_slab", () -> new SlabBlock(BlockBehaviour.Properties.copy(full.get())));
        if (wall) add(prefix + "_wall", () -> new WallBlock(BlockBehaviour.Properties.copy(full.get()).forceSolidOn()));
    }

    /** A log or wood that an axe can strip. */
    private static final class BarkBlock extends RotatedPillarBlock {
        private final Supplier<? extends Block> stripped;

        BarkBlock(Supplier<? extends Block> stripped, Properties properties) {
            super(properties);
            this.stripped = stripped;
        }

        @Nullable
        @Override
        public BlockState getToolModifiedState(BlockState state, UseOnContext context, ToolAction action, boolean simulate) {
            return action == ToolActions.AXE_STRIP ? stripped.get().defaultBlockState().setValue(AXIS, state.getValue(AXIS)) : super.getToolModifiedState(state, context, action, simulate);
        }
    }

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            // Burns and composts like the wood and plants of the game.
            for (var log : List.of(ASTRAL_LOG, ASTRAL_WOOD, STRIPPED_ASTRAL_LOG, STRIPPED_ASTRAL_WOOD)) flammable(log.get(), 5, 5);
            for (var part : List.of(ASTRAL_PLANKS, ASTRAL_STAIRS, ASTRAL_SLAB, ASTRAL_FENCE, ASTRAL_FENCE_GATE)) flammable(part.get(), 5, 20);
            flammable(ASTRAL_LEAVES.get(), 30, 60);
            flammable(STARBLOOM.get(), 60, 100);
            flammable(TWILIGHT_FERN.get(), 60, 100);
            ComposterBlock.COMPOSTABLES.put(ASTRAL_LEAVES.get().asItem(), 0.3f);
            ComposterBlock.COMPOSTABLES.put(ASTRAL_SAPLING.get().asItem(), 0.3f);
            ComposterBlock.COMPOSTABLES.put(STARBLOOM.get().asItem(), 0.65f);
            ComposterBlock.COMPOSTABLES.put(TWILIGHT_FERN.get().asItem(), 0.65f);
        });
    }

    private static void flammable(Block block, int ignite, int burn) {
        try {
            ObfuscationReflectionHelper.findMethod(FireBlock.class, "m_53444_", Block.class, int.class, int.class).invoke(Blocks.FIRE, block, ignite, burn);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
