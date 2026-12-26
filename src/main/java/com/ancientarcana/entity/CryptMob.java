package com.ancientarcana.entity;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.level.Level;

/** One of the dead of the Forgotten Crypt; what is special in its attacks is darkness. */
public abstract class CryptMob extends DungeonMob implements DarkCreature {
    protected CryptMob(EntityType<? extends CryptMob> type, Level level, int experience) { super(type, level, experience); }

    @Override protected Class<?> kin() { return DarkCreature.class; }
    @Override public MobType getMobType() { return MobType.UNDEAD; }

    /** Share of its strength, for those that are less than whole. */
    protected double power() { return 1; }

    protected final boolean blight(LivingEntity target, double damage) {
        return target.hurt(Targeting.damage(Element.DARKNESS, this, this), (float) (damage * power() * AAConfig.DARK_CREATURE_POWER.get()));
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.WITHER_SKELETON_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WITHER_SKELETON_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.WITHER_SKELETON_DEATH; }
}
