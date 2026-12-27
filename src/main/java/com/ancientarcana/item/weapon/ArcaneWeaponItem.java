package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;

/** Sword of the Arcane Beyond. Spells of the three schools can be cast with it, and are stronger, but it is not the glove: what that one gives is lost meanwhile. */
public abstract class ArcaneWeaponItem extends AbilityWeaponItem {
    private final String name;

    protected ArcaneWeaponItem(Supplier<Item> material, String name, String ability, int damage, float speed, int durability, Properties properties) {
        super(material, ability, damage, speed, durability, true, properties);
        this.name = name;
    }

    /** All Spell Power while it is in the main hand. */
    public final double spellPower() { return AAConfig.weaponValue(name + "_spell_power"); }
    protected final String spellPowerText() { return ActiveAbility.percent(name + "_spell_power"); }
    @Override public String keyHint() { return "key.staff"; }
}
