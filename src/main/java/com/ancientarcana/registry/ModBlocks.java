package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.block.ScriptoriumBlock;
import com.ancientarcana.block.ScriptoriumBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, AncientArcana.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, AncientArcana.MOD_ID);

    public static final RegistryObject<ScriptoriumBlock> ANCIENT_SCRIPTORIUM = BLOCKS.register("ancient_scriptorium",
            () -> new ScriptoriumBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2.5f).sound(SoundType.WOOD)
                    .noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(state -> state.getValue(ScriptoriumBlock.HAS_GRIMOIRE) ? 9 : 0)));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<ScriptoriumBlockEntity>> SCRIPTORIUM_ENTITY = BLOCK_ENTITIES.register("ancient_scriptorium",
            () -> BlockEntityType.Builder.of(ScriptoriumBlockEntity::new, ANCIENT_SCRIPTORIUM.get()).build(null));

    private ModBlocks() {}
}
