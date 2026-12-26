package com.ancientarcana.entity;

/** Creature of the crypt that a lich can call, for a while and weaker than the real ones. */
public interface LichServant extends DarkCreature {
    void serve(AncientLich lich);
}
