package com.ancientarcana.entity;

import com.ancientarcana.spell.Element;
import com.ancientarcana.worldgen.CitadelData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

import java.util.UUID;
import javax.annotation.Nullable;

/** Shape of one of the inhabitants of the citadel that The First Arcanist calls for a while. It gives nothing, and ends with whoever called it. */
public final class ArcaneEcho extends CitadelMob {
    public enum Form { SENTINEL, MAGE, WRAITH }

    public static final int LIFETIME = 700;
    private static final double BOLT_DAMAGE = 7;
    private static final Element[] AFFINITIES = {Element.FIRE, Element.ICE, Element.LIGHTNING, Element.LIGHT, Element.DARKNESS};
    private static final EntityDataAccessor<Integer> FORM = SynchedEntityData.defineId(ArcaneEcho.class, EntityDataSerializers.INT);

    @Nullable private UUID master;
    private long until;
    private Element affinity = Element.FIRE;

    public ArcaneEcho(EntityType<? extends ArcaneEcho> type, Level level) { super(type, level, 0); }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 45).add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ARMOR, 3).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.FOLLOW_RANGE, 32);
    }

    void serve(FirstArcanist master) {
        this.master = master.getUUID();
        until = level().getGameTime() + LIFETIME;
        entityData.set(FORM, random.nextInt(Form.values().length));
        affinity = AFFINITIES[random.nextInt(AFFINITIES.length)];
        setPersistenceRequired();
        setCanPickUpLoot(false);
    }

    public Form form() { return Form.values()[Math.floorMod(entityData.get(FORM), Form.values().length)]; }
    @Override public boolean isEcho() { return true; }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FORM, 0);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // Before the plain blows, for the forms that shoot.
        goalSelector.addGoal(1, new SkirmishGoal(50) {
            @Override public boolean canUse() { return form() != Form.SENTINEL && super.canUse(); }
            @Override protected void fire(LivingEntity target) { shoot(target, affinity, BOLT_DAMAGE, 1); }
        });
    }

    @Override protected int blowInterval() { return 30; }
    @Override protected double specialRange() { return -1; }
    @Override protected int windupTicks() { return 1; }
    @Override protected int specialInterval() { return 20; }
    @Override protected void special(ServerLevel level) {}

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || !isAlive() || master == null) return;
        if (level.getGameTime() < until && !CitadelData.get(level).isFallen(master)) return;
        level.sendParticles(ParticleTypes.WITCH, getX(), getY(0.5), getZ(), 20, 0.3, 0.5, 0.3, 0.03);
        discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (master != null) tag.putUUID("Master", master);
        tag.putLong("Until", until);
        tag.putInt("Form", form().ordinal());
        tag.putInt("Affinity", affinity.ordinal());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        master = tag.hasUUID("Master") ? tag.getUUID("Master") : null;
        until = tag.getLong("Until");
        entityData.set(FORM, tag.getInt("Form"));
        affinity = Element.values()[Math.floorMod(tag.getInt("Affinity"), Element.values().length)];
    }

    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropExperience() { return false; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.VEX_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.VEX_DEATH; }
}
