package com.ancientarcana.spell;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.CastingFocus;
import com.ancientarcana.magic.MagicStats;
import com.ancientarcana.magic.PlayerMagic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Snapshot of everything that modifies one cast: caster, glove and enchantments. */
public final class SpellContext {
    private final Spell spell;
    private final ServerPlayer caster;
    private final PlayerMagic magic;
    private final double power;
    /** Power without what the armor and the staff may not add to durations and curses. */
    private final double lastingPower;
    private final double rangeMultiplier;
    private final double costMultiplier;

    public SpellContext(Spell spell, ServerPlayer caster, PlayerMagic magic) {
        this.spell = spell;
        this.caster = caster;
        this.magic = magic;
        boolean glove = CastingFocus.hasFocus(caster, spell);
        double staff = CastingFocus.staffPower(caster, spell), enchant = MagicStats.powerMultiplier(caster, spell) + staff;
        double glovePower = glove ? AAConfig.GLOVE_POWER.get() : 1;
        double gloveRange = glove ? AAConfig.GLOVE_RANGE.get() : 1;
        // Wind deals no damage, so its power enchantments extend the affected distance instead.
        boolean wind = spell.element() == Element.WIND;
        this.power = wind ? glovePower : glovePower * enchant;
        this.lastingPower = power - (wind ? 0 : glovePower * (MagicStats.attunedPower(caster, spell.school()) + staff));
        this.rangeMultiplier = wind ? gloveRange * enchant : gloveRange;
        this.costMultiplier = MagicStats.costMultiplier(caster);
    }

    public ServerPlayer caster() { return caster; }
    public PlayerMagic magic() { return magic; }
    public ServerLevel level() { return caster.serverLevel(); }
    public boolean creative() { return caster.getAbilities().instabuild; }
    public double power() { return power; }
    public double costMultiplier() { return costMultiplier; }
    public Vec3 eye() { return caster.getEyePosition(); }
    public Vec3 look() { return caster.getLookAngle(); }

    /** Raw balance parameter. */
    public double param(String key) { return spell.param(key); }
    public int ticks(String key) { return (int) Math.round(spell.param(key) * 20); }
    /** Parameter multiplied by spell power (damage, healing, ...). */
    public float powered(String key) { return (float) (spell.param(key) * power); }
    /** The same without the equipment that must not deepen curses. */
    public float lasting(String key) { return (float) (spell.param(key) * lastingPower); }
    /** The same for what heals, which a staff may improve. */
    public float healing(String key) { return (float) (powered(key) * CastingFocus.healingMultiplier(caster, spell)); }
    public int poweredTicks(String key) { return (int) Math.round(spell.param(key) * 20 * lastingPower); }
    /** Parameter multiplied by the range bonuses. */
    public double ranged(String key) { return spell.param(key) * rangeMultiplier; }
}
