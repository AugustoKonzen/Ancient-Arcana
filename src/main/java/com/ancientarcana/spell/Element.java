package com.ancientarcana.spell;

import com.ancientarcana.AncientArcana;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;

/** Damage flavour of a spell. Also decides which power enchantment improves it. */
public enum Element {
    WIND("spell_wind"),
    FIRE("spell_fire"),
    ICE("spell_ice"),
    EARTH("spell_earth"),
    LIGHTNING("spell_lightning"),
    LIGHT("spell_light"),
    DARKNESS("spell_darkness"),
    /** No enchantment improves it. */
    CHAOS("spell_chaos"),
    /** The three schools at once, which is none of them. */
    ARCANE("spell_arcane");

    public final ResourceKey<DamageType> damageType;

    Element(String damageType) {
        this.damageType = ResourceKey.create(Registries.DAMAGE_TYPE, AncientArcana.id(damageType));
    }
}
