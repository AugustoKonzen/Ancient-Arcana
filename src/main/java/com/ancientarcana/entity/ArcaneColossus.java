package com.ancientarcana.entity;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.CitadelBlocks;
import com.ancientarcana.spell.Element;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** Guardian of the greatest halls. One of its blows runs along the ground, so whoever is in the air is safe from it; the other one is not of this ground. */
public final class ArcaneColossus extends CitadelMob {
    private static final double RUPTURE_RADIUS = 6, RUPTURE_DAMAGE = 24, PULSE_RADIUS = 5, PULSE_DAMAGE = 18;
    private static final int RUPTURE_WINDUP = 20, RUPTURE_INTERVAL = 200, PULSE_WINDUP = 24, PULSE_INTERVAL = 300, GAP = 40;

    /** Each has its own rest; what DungeonMob counts is only the pause between the two. */
    private int ruptureRest, pulseRest = 80;
    private boolean pulsing;

    public ArcaneColossus(EntityType<? extends ArcaneColossus> type, Level level) {
        super(type, level, 36);
        setMaxUpStep(1);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 180).add(Attributes.ATTACK_DAMAGE, 22).add(Attributes.ARMOR, 14).add(Attributes.ARMOR_TOUGHNESS, 4)
                .add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.KNOCKBACK_RESISTANCE, 0.4).add(Attributes.ATTACK_KNOCKBACK, 1).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override protected int blowInterval() { return 40; }
    @Override protected double specialRange() { return ruptureRest == 0 ? RUPTURE_RADIUS - 0.5 : pulseRest == 0 ? PULSE_RADIUS - 0.5 : -1; }
    @Override protected int windupTicks() { return (pulsing = ruptureRest > 0) ? PULSE_WINDUP : RUPTURE_WINDUP; }
    @Override protected int specialInterval() { return GAP; }

    @Override
    protected void customServerAiStep() {
        if (ruptureRest > 0) ruptureRest--;
        if (pulseRest > 0) pulseRest--;
        super.customServerAiStep();
    }

    @Override
    protected void onWindup(ServerLevel level, LivingEntity target) {
        level.addFreshEntity(SpellVisual.arcane(level, position(), pulsing ? PULSE_WINDUP : RUPTURE_WINDUP, (float) (pulsing ? PULSE_RADIUS : RUPTURE_RADIUS) * 2, ArcaneBolt.color(pulsing ? Element.ARCANE : Element.EARTH)));
        playSound(pulsing ? SoundEvents.BEACON_ACTIVATE : SoundEvents.RAVAGER_ROAR, 1.2f, 0.5f);
    }

    @Override
    protected void special(ServerLevel level) {
        double radius = pulsing ? PULSE_RADIUS : RUPTURE_RADIUS;
        for (LivingEntity e : outsiders(radius, pulsing ? 3 : 1)) {
            if (pulsing) strike(e, Element.ARCANE, PULSE_DAMAGE);
            else if (e.onGround() && strike(e, Element.EARTH, RUPTURE_DAMAGE)) throwBack(this, e, 1.3);
        }
        ParticleOptions particle = pulsing ? ParticleTypes.WITCH : new BlockParticleOption(ParticleTypes.BLOCK, CitadelBlocks.CITADEL_STONE.get().defaultBlockState());
        for (double r = 1; r <= radius; r++) SpellFx.ring(level, particle, position().add(0, pulsing ? 1 : 0.2, 0), r, (int) (r * 12));
        SpellFx.sound(level, position(), pulsing ? SoundEvents.WARDEN_SONIC_BOOM : SoundEvents.GENERIC_EXPLODE, 1, 0.6f);
        if (pulsing) pulseRest = PULSE_INTERVAL;
        else ruptureRest = RUPTURE_INTERVAL;
    }

    /** Away and up, as much as the target resists. */
    static void throwBack(Entity from, LivingEntity target, double strength) {
        double left = strength * (1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (left > 0) Targeting.push(target, target.position().subtract(from.position()).multiply(1, 0, 1).normalize().scale(left).add(0, 0.45 * Math.min(1, left), 0));
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.DEEPSLATE_STEP; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.IRON_GOLEM_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.IRON_GOLEM_DEATH; }
}
