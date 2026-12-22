package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.BrazierBlock;
import com.ancientarcana.block.PrimordialAltarBlock;
import com.ancientarcana.block.RuneBlock;
import com.ancientarcana.block.ScriptoriumBlock;
import com.ancientarcana.block.ScriptoriumBlockEntity;
import com.ancientarcana.block.SealBlock;
import com.ancientarcana.elemental.Affinity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, AncientArcana.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, AncientArcana.MOD_ID);

    public static final RegistryObject<ScriptoriumBlock> ANCIENT_SCRIPTORIUM = BLOCKS.register("ancient_scriptorium",
            () -> new ScriptoriumBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2.5f).sound(SoundType.WOOD)
                    .noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(state -> state.getValue(ScriptoriumBlock.HAS_GRIMOIRE) ? 9 : 0)));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<ScriptoriumBlockEntity>> SCRIPTORIUM_ENTITY = BLOCK_ENTITIES.register("ancient_scriptorium",
            () -> BlockEntityType.Builder.of(ScriptoriumBlockEntity::new, ANCIENT_SCRIPTORIUM.get()).build(null));

    // --- Elemental Temple

    public static final RegistryObject<Block> ARCANE_STONE = arcane("ancient_arcane_stone");
    public static final RegistryObject<Block> ARCANE_BRICKS = arcane("ancient_arcane_stone_bricks");
    public static final RegistryObject<Block> CRACKED_ARCANE_BRICKS = arcane("cracked_ancient_arcane_stone_bricks");
    public static final RegistryObject<Block> ARCANE_TILES = arcane("ancient_arcane_stone_tiles");
    /** Shrugs off explosions, but a pickaxe always works. */
    public static final RegistryObject<Block> PRIMORDIAL_STONE = BLOCKS.register("primordial_stone",
            () -> new Block(stone().strength(8, 1200).sound(SoundType.DEEPSLATE)));
    public static final RegistryObject<BrazierBlock> ELEMENTAL_BRAZIER = BLOCKS.register("elemental_brazier",
            () -> new BrazierBlock(stone().strength(2.5f, 6).sound(SoundType.LANTERN).noOcclusion().lightLevel(state -> 14)));
    /** Has no item: it comes and goes with the boss. */
    public static final RegistryObject<PrimordialAltarBlock> PRIMORDIAL_ALTAR = BLOCKS.register("primordial_altar",
            () -> new PrimordialAltarBlock(stone().strength(-1, 3600000).noLootTable().noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(state -> 12)));
    public static final Map<Affinity, RegistryObject<Block>> RUNES = new EnumMap<>(Affinity.class);
    public static final Map<Affinity, RegistryObject<SealBlock>> SEALS = new EnumMap<>(Affinity.class);

    static {
        for (Affinity a : Affinity.values()) {
            RUNES.put(a, BLOCKS.register(a.getSerializedName() + "_rune", () -> new RuneBlock(a, stone().strength(2, 6).lightLevel(state -> 13))));
            SEALS.put(a, BLOCKS.register(a.getSerializedName() + "_seal",
                    () -> new SealBlock(a, stone().strength(20, 1200).pushReaction(PushReaction.BLOCK).lightLevel(state -> state.getValue(SealBlock.ACTIVE) ? 15 : 7))));
        }
    }

    private ModBlocks() {}

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BLUE).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE_BRICKS);
    }

    private static RegistryObject<Block> arcane(String name) { return BLOCKS.register(name, () -> new Block(stone().strength(2, 6))); }
}
