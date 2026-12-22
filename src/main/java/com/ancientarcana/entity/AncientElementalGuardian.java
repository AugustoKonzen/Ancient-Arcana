package com.ancientarcana.entity;

import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.worldgen.TempleSpawns;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

import javax.annotation.Nullable;

/** Stone warrior that still defends the temple. */
public final class AncientElementalGuardian extends ElementalConstruct {
    public AncientElementalGuardian(EntityType<? extends AncientElementalGuardian> type, Level level) {
        super(type, level);
        xpReward = 15;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ARMOR, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.KNOCKBACK_RESISTANCE, 0.5).add(Attributes.FOLLOW_RANGE, 20);
    }

    /** Those that appear in a wing share its affinity; the first ones are given it when the temple is built. */
    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData group, @Nullable CompoundTag tag) {
        Affinity home = reason == MobSpawnType.NATURAL ? TempleSpawns.affinityAt(level.getLevel(), blockPosition()) : null;
        setAffinity(home != null ? home : Affinity.byIndex(level.getRandom().nextInt(Affinity.values().length)));
        return super.finalizeSpawn(level, difficulty, reason, group, tag);
    }

    @Override protected double specialRange() { return 4; }
    @Override protected int windupTicks() { return 16; }
    @Override protected int cooldownTicks() { return 140 + random.nextInt(60); }
    @Override protected void special(ServerLevel level) { wave(level, affinity(), 4, 5, false, 0.6); }
}
