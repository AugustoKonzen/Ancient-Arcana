package com.ancientarcana.entity;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** Inhabitant of the Ruined Sanctuary that walks; what is special in its attacks is light. */
public abstract class SanctuaryMob extends DungeonMob implements LightCreature {
    protected SanctuaryMob(EntityType<? extends SanctuaryMob> type, Level level, int experience) { super(type, level, experience); }

    @Override protected Class<?> kin() { return LightCreature.class; }

    protected static float scaled(double damage) { return (float) (damage * AAConfig.LIGHT_CREATURE_POWER.get()); }

    protected final boolean burn(LivingEntity target, double damage) { return target.hurt(Targeting.damage(Element.LIGHT, this, this), scaled(damage)); }

    protected static boolean isOutsider(LivingEntity entity) { return !(entity instanceof LightCreature) && entity.isAlive(); }
}
