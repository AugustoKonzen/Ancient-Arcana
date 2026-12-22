package com.ancientarcana.entity;

import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.magic.SpellFx;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Slow and very resistant; its fists throw far and its slam shakes the ground. */
public final class ElementalGolem extends ElementalConstruct {
    public ElementalGolem(EntityType<? extends ElementalGolem> type, Level level) {
        super(type, level);
        setMaxUpStep(1);
        setAffinity(Affinity.EARTH);
        xpReward = 30;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 110).add(Attributes.ATTACK_DAMAGE, 13).add(Attributes.ARMOR, 10)
                .add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.ATTACK_KNOCKBACK, 2).add(Attributes.FOLLOW_RANGE, 20);
    }

    @Override protected double specialRange() { return 5; }
    @Override protected int windupTicks() { return 24; }
    @Override protected int cooldownTicks() { return 160 + random.nextInt(60); }

    @Override
    protected void special(ServerLevel level) {
        wave(level, affinity(), 6, 9, true, 1);
        BlockState ground = level.getBlockState(getOnPos());
        if (!ground.isAir()) SpellFx.ring(level, new BlockParticleOption(ParticleTypes.BLOCK, ground), position().add(0, 0.1, 0), 3, 60);
        SpellFx.sound(level, position(), SoundEvents.DEEPSLATE_BREAK, 2, 0.5f);
    }
}
