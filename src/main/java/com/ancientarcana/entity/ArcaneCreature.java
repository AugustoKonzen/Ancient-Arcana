package com.ancientarcana.entity;

import net.minecraft.world.entity.LivingEntity;

/** Inhabitant of the Arcane Citadel or of the ruptures around it. They do not harm each other. The methods describe their pose to the renderers. */
public interface ArcaneCreature {
    /** 0: at rest, 1: about to strike. */
    default float raisedArms(float partialTick) { return 0; }
    default boolean isGuarding() { return false; }
    /** Whether it was called for a moment; it leaves nothing behind. */
    default boolean isEcho() { return false; }

    static boolean isOutsider(LivingEntity entity) { return !(entity instanceof ArcaneCreature) && entity.isAlive() && !entity.isSpectator(); }
}
