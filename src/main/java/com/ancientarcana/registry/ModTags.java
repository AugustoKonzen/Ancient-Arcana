package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    /** Entities that Frozen Prison can only slow down. */
    public static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, AncientArcana.id("bosses"));
    /** Interactive blocks that should not steal the click from a spell. */
    public static final TagKey<Block> CAST_THROUGH = TagKey.create(Registries.BLOCK, AncientArcana.id("cast_through"));

    private ModTags() {}
}
