package com.ancientarcana.entity;

import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.spell.Element;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shred of the rupture itself. It seems to float, but it walks; the only creature of its kind that wanders out of the citadel. */
public final class RiftWraith extends CitadelMob {
    private static final double BOLT_DAMAGE = 9, DASH = 6, DASH_DAMAGE = 12, DASH_SPEED = 0.9;
    private static final int WINDUP = 16, MOST_AROUND = 3;

    private final Lunge lunge = new Lunge();

    public RiftWraith(EntityType<? extends RiftWraith> type, Level level) { super(type, level, 12); }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 55).add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.ARMOR, 4)
                .add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 24);
    }

    /** In the dark like any monster, but never many of them around. */
    public static boolean canAppear(EntityType<RiftWraith> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return checkMonsterSpawnRules(type, level, reason, pos, random) && (reason != MobSpawnType.NATURAL || level.getEntitiesOfClass(RiftWraith.class, new AABB(pos).inflate(64)).size() < MOST_AROUND);
    }

    @Override protected int blowInterval() { return 30; }
    @Override protected double specialRange() { return DASH; }
    @Override protected int windupTicks() { return WINDUP; }
    @Override protected int specialInterval() { return 200 - WINDUP; }

    @Override
    protected Goal combatGoal() {
        return new SkirmishGoal(50) {
            @Override protected boolean touches() { return false; }
            @Override protected void fire(LivingEntity target) { shoot(target, Element.ARCANE, BOLT_DAMAGE, 1); }
        };
    }

    @Override
    protected void onWindup(ServerLevel level, LivingEntity target) {
        SpellFx.around(level, ParticleTypes.REVERSE_PORTAL, this, 30, 0.05);
        playSound(SoundEvents.PHANTOM_SWOOP, 1, 0.5f);
    }

    @Override
    protected void special(ServerLevel level) {
        LivingEntity target = getTarget();
        lunge.begin(this, target == null ? Vec3.ZERO : target.position().subtract(position()), DASH, DASH_SPEED);
        playSound(SoundEvents.ENDERMAN_TELEPORT, 0.8f, 0.6f);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!lunge.isActive()) return;
        SpellFx.around((ServerLevel) level(), ParticleTypes.WITCH, this, 5, 0.01);
        for (LivingEntity hit : lunge.tick(this, 0.4, ArcaneCreature::isOutsider)) {
            strike(hit, Element.ARCANE, DASH_DAMAGE);
            lunge.stop(this);
            break;
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && random.nextInt(2) == 0) level().addParticle(ParticleTypes.PORTAL, getRandomX(0.7), getRandomY(), getRandomZ(0.7), 0, -0.2, 0);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENDERMAN_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.VEX_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.VEX_DEATH; }
}
