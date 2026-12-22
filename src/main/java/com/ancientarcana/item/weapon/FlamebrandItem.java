package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.magic.SpellFx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Heats up with each blow and lets all the heat go in a burst when it is full. */
public final class FlamebrandItem extends ElementalWeaponItem {
    private static final String HEAT = "Heat", HEATED_AT = "HeatedAt";
    private static final int COOLING = 100;

    public FlamebrandItem(Properties properties) { super(Affinity.FIRE, 9, 1.6f, true, properties); }

    @Override
    protected Object[] descriptionArgs() { return new Object[]{AAConfig.weapon("flamebrand_max_heat"), AAConfig.weapon("flamebrand_burst_damage")}; }

    public static int heat(ItemStack stack, long now) {
        CompoundTag tag = stack.getTag();
        return tag == null || now - tag.getLong(HEATED_AT) > COOLING ? 0 : tag.getInt(HEAT);
    }

    @Override
    protected void onChargedHit(ServerLevel level, ItemStack stack, LivingEntity target, LivingEntity attacker) {
        int heat = heat(stack, level.getGameTime()) + 1;
        target.setSecondsOnFire(2 + heat);
        strike(attacker, target, heat * AAConfig.weaponValue("flamebrand_damage_per_heat"));
        SpellFx.around(level, ParticleTypes.FLAME, target, 5 * heat, 0.04);
        if (heat >= AAConfig.weaponValue("flamebrand_max_heat")) {
            heat = 0;
            for (LivingEntity enemy : enemiesAround(attacker, target, 3.5)) {
                strike(attacker, enemy, AAConfig.weaponValue("flamebrand_burst_damage"));
                enemy.setSecondsOnFire(5);
            }
            SpellFx.ring(level, ParticleTypes.FLAME, target.position().add(0, 0.3, 0), 2.5, 40);
            SpellFx.around(level, ParticleTypes.LAVA, target, 12, 0.1);
            SpellFx.sound(level, target.position(), SoundEvents.GENERIC_EXPLODE, 0.6f, 1.6f);
        }
        stack.getOrCreateTag().putInt(HEAT, heat);
        stack.getOrCreateTag().putLong(HEATED_AT, level.getGameTime());
    }
}
