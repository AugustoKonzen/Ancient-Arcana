package com.ancientarcana.block;

import net.minecraft.util.StringRepresentable;

/** Halves of the two-block scriptorium. The main one owns the block entity and drops the item. */
public enum ScriptoriumPart implements StringRepresentable {
    MAIN("main"), SIDE("side");

    private final String name;

    ScriptoriumPart(String name) { this.name = name; }

    @Override public String getSerializedName() { return name; }
}
