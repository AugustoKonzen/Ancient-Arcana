package com.ancientarcana.worldgen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.entity.LightCreature;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.worldgen.SanctuaryPiece.Part;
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
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.List;

/**
 * The inhabitants of the sanctuary keep appearing in it without any spawner, like those of the Elemental Temple. The file of the
 * structure says how often; here each wing keeps its own, and no place is ever flooded with them.
 */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID)
public final class SanctuarySpawns {
    private static final int NEIGHBORHOOD = 24;

    private SanctuarySpawns() {}

    @Nullable
    private static SanctuaryPiece pieceAt(ServerLevel level, BlockPos pos) {
        for (StructurePiece piece : level.structureManager().getStructureWithPieceAt(pos, SanctuaryStructure.KEY).getPieces()) {
            if (piece instanceof SanctuaryPiece ours && piece.getBoundingBox().isInside(pos)) return ours;
        }
        return null;
    }

    @SubscribeEvent
    public static void choose(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() != MobCategory.MONSTER || !(event.getLevel() instanceof ServerLevel level)) return;
        List<MobSpawnSettings.SpawnerData> ours = event.getSpawnerDataList().stream().filter(data -> isOurs(data.type)).toList();
        if (ours.isEmpty()) return;
        SanctuaryPiece piece = pieceAt(level, event.getPos());
        boolean quiet = piece == null || !piece.isInhabited(level, event.getPos()) || isFull(level, event.getPos());
        for (MobSpawnSettings.SpawnerData data : ours) if (quiet || !lives(data.type, piece.part())) event.removeSpawnerData(data);
    }

    private static boolean isFull(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(NEIGHBORHOOD), m -> m instanceof LightCreature).size() >= AAConfig.SANCTUARY_SPAWN_LIMIT.get();
    }

    private static boolean isOurs(EntityType<?> type) {
        return type == ModEntities.RADIANT_SPIRIT.get() || type == ModEntities.FALLEN_GUARDIAN.get() || type == ModEntities.CATHEDRAL_SENTINEL.get() || type == ModEntities.LOST_ACOLYTE.get();
    }

    private static boolean lives(EntityType<?> type, Part part) {
        if (type == ModEntities.FALLEN_GUARDIAN.get()) return true;
        if (type == ModEntities.CATHEDRAL_SENTINEL.get()) return part == Part.RESOLVE;
        if (type == ModEntities.LOST_ACOLYTE.get()) return part == Part.PURITY || part == Part.CATACOMBS;
        return part == Part.MERCY || part == Part.NAVE || part == Part.BELL_TOWER;
    }

    /** Candles and runes light the sanctuary, so light does not keep them away. */
    private static boolean canSpawn(EntityType<? extends Mob> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && Mob.checkMobSpawnRules(type, level, reason, pos, random);
    }

    @Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Placements {
        @SubscribeEvent
        public static void register(SpawnPlacementRegisterEvent event) {
            add(event, ModEntities.RADIANT_SPIRIT.get());
            add(event, ModEntities.FALLEN_GUARDIAN.get());
            add(event, ModEntities.CATHEDRAL_SENTINEL.get());
            add(event, ModEntities.LOST_ACOLYTE.get());
        }

        private static <T extends Mob> void add(SpawnPlacementRegisterEvent event, EntityType<T> type) {
            event.register(type, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, SanctuarySpawns::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        }
    }
}
