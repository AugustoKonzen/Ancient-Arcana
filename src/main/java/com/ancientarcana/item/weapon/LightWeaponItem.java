package com.ancientarcana.item.weapon;

import com.ancientarcana.registry.ModItems;

/** Weapon of Light. */
public abstract class LightWeaponItem extends AbilityWeaponItem {
    protected LightWeaponItem(String ability, int damage, float speed, int durability, boolean sweeps, Properties properties) {
        super(() -> ModItems.RADIANT_CRYSTAL.get(), ability, damage, speed, durability, sweeps, properties);
    }
}
