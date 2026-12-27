package com.ancientarcana.entity;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.effect.CurseEffect;
import com.ancientarcana.magic.Ground;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.Spells;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Disciple of the three schools, which still answer, one at a time. Every one of its spells is seen coming. */
public final class ConvergenceMage extends CitadelMob {
    private enum Art { FIRE_BURST, FROST_ORB, RADIANT_RAY, DARK_HEX }

    private static final double RANGE = 16, BURST_DAMAGE = 12, BURST_RADIUS = 2, FROST_DAMAGE = 10, RAY_DAMAGE = 14, HEX_DAMAGE = 10;
    private static final int WINDUP = 20;

    private Art art = Art.FIRE_BURST;
    private int repeated;
    private Vec3 mark = Vec3.ZERO;

    public ConvergenceMage(EntityType<? extends ConvergenceMage> type, Level level) { super(type, level, 20); }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 70).add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.ARMOR, 6)
                .add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override protected int blowInterval() { return 25; }
    @Override protected double specialRange() { return RANGE; }
    @Override protected int windupTicks() { return WINDUP; }
    /** From four to seven seconds between two spells. */
    @Override protected int specialInterval() { return 80 - WINDUP + random.nextInt(61); }
    @Override protected Goal combatGoal() { return new SkirmishGoal(0); }

    @Override
    protected void onWindup(ServerLevel level, LivingEntity target) {
        Art next = Art.values()[random.nextInt(Art.values().length)];
        if (next == art && repeated >= 2) next = Art.values()[(next.ordinal() + 1 + random.nextInt(Art.values().length - 1)) % Art.values().length];
        repeated = next == art ? repeated + 1 : 1;
        art = next;
        mark = target.getBoundingBox().getCenter();
        if (art == Art.FIRE_BURST) {
            mark = new Vec3(target.getX(), Ground.find(level, target.getX(), target.getY(), target.getZ(), 6).orElse(target.getY()), target.getZ());
            level.addFreshEntity(SpellVisual.arcane(level, mark, WINDUP, (float) BURST_RADIUS * 2, ArcaneBolt.color(Element.FIRE)));
        }
        playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 0.8f, 0.8f + art.ordinal() * 0.2f);
    }

    private Element element() {
        return switch (art) {
            case FIRE_BURST -> Element.FIRE;
            case FROST_ORB -> Element.ICE;
            case RADIANT_RAY -> Element.LIGHT;
            case DARK_HEX -> Element.DARKNESS;
        };
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!isPose(Pose.WINDUP) || tickCount % 3 != 0) return;
        ServerLevel level = (ServerLevel) level();
        level.sendParticles(ArcaneBolt.particle(element()), getX(), getY() + getBbHeight() + 0.2, getZ(), 3, 0.25, 0.1, 0.25, 0.01);
        if (art == Art.RADIANT_RAY) SpellFx.line(level, ParticleTypes.END_ROD, getEyePosition(), rayEnd(), 1.5);
    }

    /** The ray goes where the target was when it was announced. */
    private Vec3 rayEnd() {
        Vec3 eye = getEyePosition();
        return Targeting.clipBlocks(this, eye, eye.add(mark.subtract(eye).normalize().scale(RANGE))).getLocation();
    }

    @Override
    protected void special(ServerLevel level) {
        LivingEntity target = getTarget();
        switch (art) {
            case FIRE_BURST -> {
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(mark, mark).inflate(BURST_RADIUS, 2, BURST_RADIUS), ArcaneCreature::isOutsider)) {
                    if (e.position().subtract(mark).horizontalDistance() <= BURST_RADIUS && Targeting.clipBlocks(this, mark.add(0, 0.8, 0), e.getEyePosition()).getType() == HitResult.Type.MISS) strike(e, Element.FIRE, BURST_DAMAGE);
                }
                level.sendParticles(ParticleTypes.FLAME, mark.x, mark.y + 0.5, mark.z, 60, 0.9, 0.5, 0.9, 0.05);
                SpellFx.sound(level, mark, SoundEvents.FIRECHARGE_USE, 1.2f, 0.7f);
            }
            case RADIANT_RAY -> {
                Vec3 eye = getEyePosition(), end = rayEnd();
                for (LivingEntity e : Targeting.alongLine(level, eye, end, 0.3, ArcaneCreature::isOutsider)) strike(e, Element.LIGHT, RAY_DAMAGE);
                SpellFx.line(level, ParticleTypes.END_ROD, eye, end, 0.25);
                SpellFx.sound(level, position(), SoundEvents.BEACON_DEACTIVATE, 1.2f, 1.8f);
            }
            case FROST_ORB -> {
                if (target != null) shoot(target, Element.ICE, FROST_DAMAGE, 0.8f).leaving(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            }
            case DARK_HEX -> {
                if (target != null) shoot(target, Element.DARKNESS, HEX_DAMAGE, 0.9f).leaving(curse(80));
            }
        }
        swing(InteractionHand.MAIN_HAND);
    }

    /** The one of the spell, without anything that deepens it. */
    static MobEffectInstance curse(int ticks) { return new MobEffectInstance(ModEffects.CURSE.get(), ticks, CurseEffect.amplifierFor((float) Spells.get(AncientArcana.id("curse")).param("damage_bonus"))); }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.EVOKER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.EVOKER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.EVOKER_DEATH; }
}
