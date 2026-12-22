package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.entity.SpellVisual;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.registry.ModTags;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Quick blade: every blow slows the victim more, until it freezes. Bosses are only slowed. */
public final class FrostfangItem extends ElementalWeaponItem {
    /** Slowness level after which the next blow freezes. */
    private static final int COLDEST = 3;

    public FrostfangItem(Properties properties) { super(Affinity.ICE, 7, 2.0f, true, properties); }

    @Override protected Object[] descriptionArgs() { return new Object[]{COLDEST + 1, AAConfig.weapon("frostfang_freeze_seconds")}; }

    @Override
    protected void onChargedHit(ServerLevel level, ItemStack stack, LivingEntity target, LivingEntity attacker) {
        SpellFx.around(level, ParticleTypes.SNOWFLAKE, target, 8, 0.03);
        MobEffectInstance chill = target.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        int next = chill == null ? 1 : chill.getAmplifier() + 2;
        if (next <= COLDEST || target.getType().is(ModTags.BOSSES)) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, Math.min(next, COLDEST) - 1), attacker);
            return;
        }
        if (target.hasEffect(ModEffects.FROZEN.get())) return;
        target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        int ticks = (int) (AAConfig.weaponValue("frostfang_freeze_seconds") * 20);
        if (ticks <= 0) return;
        target.addEffect(new MobEffectInstance(ModEffects.FROZEN.get(), ticks, 0, false, false, true), attacker);
        level.addFreshEntity(SpellVisual.ice(level, target, ticks));
        SpellFx.sound(level, target.position(), SoundEvents.PLAYER_HURT_FREEZE, 1, 0.8f);
    }
}
