package com.ancientarcana.entity;

import net.minecraft.world.entity.LivingEntity;

/** Inhabitant of the Forgotten Crypt. They do not harm each other. The methods describe their pose to the renderers. */
public interface DarkCreature {
    /** 0: at rest, 1: about to strike. */
    default float raisedArms(float partialTick) { return 0; }
    default boolean isGuarding() { return false; }
    /** Whether it was called by a lich for a moment; it leaves nothing behind. */
    default boolean isSpectral() { return false; }

    static boolean isOutsider(LivingEntity entity) { return !(entity instanceof DarkCreature) && entity.isAlive() && !entity.isSpectator(); }
}
