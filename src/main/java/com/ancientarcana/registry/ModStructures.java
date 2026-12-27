package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.worldgen.AncientMageTowerPiece;
import com.ancientarcana.worldgen.AncientMageTowerStructure;
import com.ancientarcana.worldgen.CitadelPiece;
import com.ancientarcana.worldgen.CitadelStructure;
import com.ancientarcana.worldgen.CryptPiece;
import com.ancientarcana.worldgen.CryptStructure;
import com.ancientarcana.worldgen.ElementalTemplePiece;
import com.ancientarcana.worldgen.ElementalTempleStructure;
import com.ancientarcana.worldgen.SanctuaryPiece;
import com.ancientarcana.worldgen.SanctuaryStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModStructures {
    public static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, AncientArcana.MOD_ID);
    public static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, AncientArcana.MOD_ID);

    public static final RegistryObject<StructureType<AncientMageTowerStructure>> ANCIENT_MAGE_TOWER =
            TYPES.register("ancient_mage_tower", () -> () -> AncientMageTowerStructure.CODEC);
    public static final RegistryObject<StructurePieceType> TOWER_PIECE =
            PIECES.register("ancient_mage_tower", () -> (StructurePieceType.ContextlessType) AncientMageTowerPiece::new);

    public static final RegistryObject<StructureType<ElementalTempleStructure>> ELEMENTAL_TEMPLE =
            TYPES.register("elemental_temple", () -> () -> ElementalTempleStructure.CODEC);
    public static final RegistryObject<StructurePieceType> TEMPLE_PIECE =
            PIECES.register("elemental_temple", () -> (StructurePieceType.ContextlessType) ElementalTemplePiece::new);

    public static final RegistryObject<StructureType<SanctuaryStructure>> RUINED_SANCTUARY =
            TYPES.register("ruined_sanctuary", () -> () -> SanctuaryStructure.CODEC);
    public static final RegistryObject<StructurePieceType> SANCTUARY_PIECE =
            PIECES.register("ruined_sanctuary", () -> (StructurePieceType.ContextlessType) SanctuaryPiece::new);

    public static final RegistryObject<StructureType<CitadelStructure>> ARCANE_CITADEL =
            TYPES.register("arcane_citadel", () -> () -> CitadelStructure.CODEC);

    public static final RegistryObject<StructurePieceType> CITADEL_PIECE =
            PIECES.register("arcane_citadel", () -> (StructurePieceType.ContextlessType) CitadelPiece::new);

    public static final RegistryObject<StructureType<CryptStructure>> FORGOTTEN_CRYPT =
            TYPES.register("forgotten_crypt", () -> () -> CryptStructure.CODEC);
    public static final RegistryObject<StructurePieceType> CRYPT_PIECE =
            PIECES.register("forgotten_crypt", () -> (StructurePieceType.ContextlessType) CryptPiece::new);

    private ModStructures() {}
}
