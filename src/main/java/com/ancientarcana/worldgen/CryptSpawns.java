package com.ancientarcana.worldgen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.entity.DarkCreature;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.worldgen.CryptLayout.Region;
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

/** The dead of the crypt keep rising in it without any spawner, as in the other dungeons: each level keeps its own, up to a limit, and none in the last chamber. */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID)
public final class CryptSpawns {
    private static final int NEIGHBORHOOD = 24;

    private CryptSpawns() {}

    /** Level of the crypt at an empty place under the ground; null anywhere else. */
    @Nullable
    private static Region regionAt(ServerLevel level, BlockPos pos) {
        for (StructurePiece piece : level.structureManager().getStructureWithPieceAt(pos, CryptStructure.KEY).getPieces()) {
            if (piece instanceof CryptPiece ours && ours.part() == CryptPiece.Part.UNDERGROUND && piece.getBoundingBox().isInside(pos)) return CryptLayout.regionAt(ours.layout().local(pos));
        }
        return null;
    }

    @SubscribeEvent
    public static void choose(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() != MobCategory.MONSTER || !(event.getLevel() instanceof ServerLevel level)) return;
        List<MobSpawnSettings.SpawnerData> ours = event.getSpawnerDataList().stream().filter(data -> isOurs(data.type)).toList();
        if (ours.isEmpty()) return;
        Region region = regionAt(level, event.getPos());
        boolean quiet = region == null || region == Region.CHAMBER || isFull(level, event.getPos());
        for (MobSpawnSettings.SpawnerData data : ours) if (quiet || !lives(data.type, region)) event.removeSpawnerData(data);
    }

    private static boolean isFull(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(NEIGHBORHOOD), m -> m instanceof DarkCreature).size() >= AAConfig.CRYPT_SPAWN_LIMIT.get();
    }

    private static boolean isOurs(EntityType<?> type) {
        return type == ModEntities.RESTLESS_SOUL.get() || type == ModEntities.CRYPT_KNIGHT.get() || type == ModEntities.GRAVE_STALKER.get() || type == ModEntities.BONE_COLOSSUS.get();
    }

    private static boolean lives(EntityType<?> type, Region region) {
        if (type == ModEntities.CRYPT_KNIGHT.get()) return true;
        if (type == ModEntities.RESTLESS_SOUL.get()) return region == Region.ARCHIVE;
        if (type == ModEntities.GRAVE_STALKER.get()) return region != Region.ARCHIVE;
        return region == Region.OSSUARY;
    }

    /** Lanterns and runes light the crypt, so light does not keep them away. */
    private static boolean canSpawn(EntityType<? extends Mob> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && Mob.checkMobSpawnRules(type, level, reason, pos, random);
    }

    @Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Placements {
        @SubscribeEvent
        public static void register(SpawnPlacementRegisterEvent event) {
            add(event, ModEntities.RESTLESS_SOUL.get());
            add(event, ModEntities.CRYPT_KNIGHT.get());
            add(event, ModEntities.GRAVE_STALKER.get());
            add(event, ModEntities.BONE_COLOSSUS.get());
        }

        private static <T extends Mob> void add(SpawnPlacementRegisterEvent event, EntityType<T> type) {
            event.register(type, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CryptSpawns::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        }
    }
}
