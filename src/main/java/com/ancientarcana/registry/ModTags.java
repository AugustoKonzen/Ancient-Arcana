package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    /** Entities that Frozen Prison can only slow down. */
    public static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, AncientArcana.id("bosses"));
    /** Interactive blocks that should not steal the click from a spell. */
    public static final TagKey<Block> CAST_THROUGH = TagKey.create(Registries.BLOCK, AncientArcana.id("cast_through"));
    /** Damage reduced by Elemental Resistance: the five elements of the mod and their obvious vanilla counterparts. */
    public static final TagKey<DamageType> ELEMENTAL_DAMAGE = TagKey.create(Registries.DAMAGE_TYPE, AncientArcana.id("elemental"));
    /** Damage reduced by Light Resistance. */
    public static final TagKey<DamageType> LIGHT_DAMAGE = TagKey.create(Registries.DAMAGE_TYPE, AncientArcana.id("light"));
    /** Damage reduced by Darkness Resistance. */
    public static final TagKey<DamageType> DARKNESS_DAMAGE = TagKey.create(Registries.DAMAGE_TYPE, AncientArcana.id("darkness"));

    /** Energy of the convergence, which only Magic Resistance reduces. */
    public static final TagKey<DamageType> ARCANE_DAMAGE = TagKey.create(Registries.DAMAGE_TYPE, AncientArcana.id("arcane"));
    /** Ground of The Arcane Beyond, on which its crystals and plants appear. */
    public static final TagKey<Block> BEYOND_TERRAIN = TagKey.create(Registries.BLOCK, AncientArcana.id("beyond_terrain"));
    /** Everything the world itself makes there, which a new portal may clear away. */
    public static final TagKey<Block> BEYOND_NATURAL = TagKey.create(Registries.BLOCK, AncientArcana.id("beyond_natural"));

    private ModTags() {}
}
