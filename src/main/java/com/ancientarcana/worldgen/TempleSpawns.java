package com.ancientarcana.worldgen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.List;

/**
 * The temple is where the elemental creatures live: they keep appearing in it like the inhabitants of a nether fortress.
 * Which ones, and how often, is in the file of the structure; here each wing keeps only its own.
 */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID)
public final class TempleSpawns {
    private TempleSpawns() {}

    @Nullable
    private static ElementalTemplePiece pieceAt(ServerLevel level, BlockPos pos) {
        // The entrance shaft and the chambers touch the boxes of the wings, so the exact piece is looked for.
        for (StructurePiece piece : level.structureManager().getStructureWithPieceAt(pos, TempleSeals.TEMPLE).getPieces()) {
            if (piece instanceof ElementalTemplePiece temple && piece.getBoundingBox().isInside(pos)) return temple;
        }
        return null;
    }

    /** Element of the wing at a position, or null outside the wings. */
    @Nullable
    public static Affinity affinityAt(ServerLevel level, BlockPos pos) {
        ElementalTemplePiece piece = pieceAt(level, pos);
        return piece == null || piece.wing() == null ? null : piece.wing().affinity();
    }

    @SubscribeEvent
    public static void choose(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() != MobCategory.MONSTER || !(event.getLevel() instanceof ServerLevel level)) return;
        List<MobSpawnSettings.SpawnerData> ours = event.getSpawnerDataList().stream().filter(data -> isOurs(data.type)).toList();
        if (ours.isEmpty()) return;
        ElementalTemplePiece piece = pieceAt(level, event.getPos());
        // The boss fights alone, and the ruin on the surface stays quiet.
        boolean quiet = piece == null || piece.isArena() || piece.isEntrance() || !piece.isRoom(event.getPos());
        for (MobSpawnSettings.SpawnerData data : ours) if (quiet || !lives(data.type, piece.wing())) event.removeSpawnerData(data);
    }

    private static boolean isOurs(EntityType<?> type) {
        return type == ModEntities.GUARDIAN.get() || type == ModEntities.GOLEM.get() || ModEntities.WISPS.values().stream().anyMatch(wisp -> wisp.get() == type);
    }

    /** Everything meets in the hall. Golems guard the wing of earth, and guardians the others. */
    private static boolean lives(EntityType<?> type, @Nullable TempleLayout.Wing wing) {
        if (wing == null) return true;
        if (type == ModEntities.GUARDIAN.get()) return wing.affinity() != Affinity.EARTH;
        if (type == ModEntities.GOLEM.get()) return wing.affinity() == Affinity.EARTH;
        return type == ModEntities.WISPS.get(wing.affinity()).get();
    }

    /** The temple is lit by its own runes, so light does not keep them away. */
    private static boolean canSpawn(EntityType<? extends Mob> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && Mob.checkMobSpawnRules(type, level, reason, pos, random);
    }

    @Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Placements {
        @SubscribeEvent
        public static void register(SpawnPlacementRegisterEvent event) {
            for (var wisp : ModEntities.WISPS.values()) add(event, wisp.get());
            add(event, ModEntities.GUARDIAN.get());
            add(event, ModEntities.GOLEM.get());
        }

        private static <T extends Mob> void add(SpawnPlacementRegisterEvent event, EntityType<T> type) {
            event.register(type, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, TempleSpawns::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        }
    }
}
