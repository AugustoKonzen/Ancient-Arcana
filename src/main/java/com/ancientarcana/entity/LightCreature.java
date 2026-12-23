package com.ancientarcana.entity;

/** Inhabitant of the Ruined Sanctuary. They do not harm each other. The methods describe their pose to the renderers. */
public interface LightCreature {
    /** 0: at rest, 1: about to strike. */
    default float raisedArms(float partialTick) { return 0; }
    default boolean isGuarding() { return false; }
    /** 0: folded, 1: spread. */
    default float wings(float partialTick) { return 0; }
}
