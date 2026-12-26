package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.AncientSarcophagusBlock;
import com.ancientarcana.block.BrazierBlock;
import com.ancientarcana.block.BellOfDawnBlock;
import com.ancientarcana.block.PrimordialAltarBlock;
import com.ancientarcana.block.RadiantAltarBlock;
import com.ancientarcana.block.RadiantRuneBlock;
import com.ancientarcana.block.RuneBlock;
import com.ancientarcana.block.SacredBrazierBlock;
import com.ancientarcana.block.SanctuaryBlockEntity;
import com.ancientarcana.block.SarcophagusBlock;
import com.ancientarcana.block.SarcophagusBlockEntity;
import com.ancientarcana.block.ScriptoriumBlock;
import com.ancientarcana.block.ScriptoriumBlockEntity;
import com.ancientarcana.block.SealBlock;
import com.ancientarcana.block.SoulBrazierBlock;
import com.ancientarcana.block.SoulRuneBlock;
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

    // --- Ruined Sanctuary

    public static final RegistryObject<Block> SANCTIFIED_STONE = sanctified("sanctified_stone");
    public static final RegistryObject<Block> SANCTIFIED_BRICKS = sanctified("sanctified_stone_bricks");
    public static final RegistryObject<Block> CRACKED_SANCTIFIED_BRICKS = sanctified("cracked_sanctified_stone_bricks");
    public static final RegistryObject<RadiantRuneBlock> RADIANT_RUNE = BLOCKS.register("radiant_rune", () -> new RadiantRuneBlock(light().strength(2, 6).lightLevel(state -> 10)));
    public static final RegistryObject<SacredBrazierBlock> SACRED_BRAZIER = BLOCKS.register("sacred_brazier",
            () -> new SacredBrazierBlock(light().strength(2.5f, 6).sound(SoundType.LANTERN).noOcclusion().lightLevel(state -> 12)));
    public static final RegistryObject<BellOfDawnBlock> BELL_OF_DAWN = BLOCKS.register("bell_of_dawn",
            () -> new BellOfDawnBlock(light().strength(5, 1200).sound(SoundType.ANVIL).noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(state -> 8)));
    public static final RegistryObject<Block> SANCTUM_GATE = BLOCKS.register("sanctum_gate", () -> new Block(light().strength(4, 9).pushReaction(PushReaction.BLOCK)));
    /** Can be mined with anything, and is never lost that way. */
    public static final RegistryObject<RadiantAltarBlock> RADIANT_ALTAR = BLOCKS.register("radiant_altar",
            () -> new RadiantAltarBlock(BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).sound(SoundType.STONE).strength(5, 3600000).noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(state -> 12)));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<SanctuaryBlockEntity>> SANCTUARY_ENTITY = BLOCK_ENTITIES.register("sanctuary",
            () -> BlockEntityType.Builder.of(SanctuaryBlockEntity::new, BELL_OF_DAWN.get(), RADIANT_ALTAR.get()).build(null));

    // --- Forgotten Crypt

    public static final RegistryObject<Block> NECROTIC_STONE = necrotic("necrotic_stone");
    public static final RegistryObject<Block> NECROTIC_BRICKS = necrotic("necrotic_stone_bricks");
    public static final RegistryObject<Block> CRACKED_NECROTIC_BRICKS = necrotic("cracked_necrotic_stone_bricks");
    public static final RegistryObject<SoulRuneBlock> SOUL_RUNE = BLOCKS.register("soul_rune", () -> new SoulRuneBlock(dark().strength(2, 6).lightLevel(state -> 7)));
    public static final RegistryObject<SoulBrazierBlock> SOUL_BRAZIER = BLOCKS.register("soul_brazier",
            () -> new SoulBrazierBlock(dark().strength(2.5f, 6).sound(SoundType.LANTERN).noOcclusion().lightLevel(state -> state.getValue(SoulBrazierBlock.LIT) ? 10 : 0)));
    public static final RegistryObject<SarcophagusBlock> FUNERARY_SARCOPHAGUS = BLOCKS.register("funerary_sarcophagus",
            () -> new SarcophagusBlock(dark().strength(2.5f, 6).noOcclusion().pushReaction(PushReaction.BLOCK)));
    /** Can be mined with anything, and is never lost that way. */
    public static final RegistryObject<AncientSarcophagusBlock> ANCIENT_SARCOPHAGUS = BLOCKS.register("ancient_sarcophagus",
            () -> new AncientSarcophagusBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).sound(SoundType.DEEPSLATE).strength(5, 1200).noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(state -> 7)));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<SarcophagusBlockEntity>> SARCOPHAGUS_ENTITY = BLOCK_ENTITIES.register("sarcophagus",
            () -> BlockEntityType.Builder.of(SarcophagusBlockEntity::new, FUNERARY_SARCOPHAGUS.get(), ANCIENT_SARCOPHAGUS.get()).build(null));

    private ModBlocks() {}

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BLUE).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE_BRICKS);
    }

    private static RegistryObject<Block> arcane(String name) { return BLOCKS.register(name, () -> new Block(stone().strength(2, 6))); }

    private static BlockBehaviour.Properties light() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).requiresCorrectToolForDrops().sound(SoundType.STONE);
    }

    private static RegistryObject<Block> sanctified(String name) { return BLOCKS.register(name, () -> new Block(light().strength(2, 6))); }

    private static BlockBehaviour.Properties dark() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE_BRICKS);
    }

    private static RegistryObject<Block> necrotic(String name) { return BLOCKS.register(name, () -> new Block(dark().strength(2, 6))); }
}
