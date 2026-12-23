package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.entity.SpellVisual;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.SpellScheduler;
import com.ancientarcana.registry.ModEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/** Staff of the healers. Spells of Light can be cast with it, as with the glove; see CastingFocus and SpellContext. */
public final class DawncallerItem extends LightWeaponItem {
    private static final int STEP = 10, HEAL_INTERVAL = 40;
    /** When each creature may be healed again by any of these areas, so that they never add up. */
    private static final Map<LivingEntity, Long> HEALED = new WeakHashMap<>();

    public DawncallerItem(Properties properties) { super("sanctuary", 5, 1.2f, 1800, false, properties); }

    @Override public Component obstacle(ServerPlayer player, ItemStack stack) { return null; }
    @Override public String keyHint() { return "key.staff"; }
    @Override public Object[] abilityArgs() {
        return new Object[]{AAConfig.weapon("sanctuary_radius"), AAConfig.weapon("sanctuary_seconds"), AAConfig.weapon("sanctuary_healing"), ActiveAbility.percent("sanctuary_damage_reduction")};
    }
    @Override public Object[] passiveArgs() { return new Object[]{ActiveAbility.percent("dawncaller_healing_bonus")}; }

    @Override
    public void activate(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        Vec3 center = player.position();
        int duration = (int) (AAConfig.weaponValue("sanctuary_seconds") * 20);
        level.addFreshEntity(SpellVisual.circle(level, center, duration, (float) AAConfig.weaponValue("sanctuary_radius") * 2));
        SpellFx.sound(level, center, SoundEvents.BEACON_ACTIVATE, 1.5f, 1.2f);
        tick(player, level, center, 0, duration);
    }

    private static void tick(ServerPlayer player, ServerLevel level, Vec3 center, int age, int duration) {
        if (age > duration || player.isRemoved() || player.level() != level) return;
        double radius = AAConfig.weaponValue("sanctuary_radius");
        long now = level.getGameTime();
        for (LivingEntity e : WeaponAbilities.around(player, center, radius, e -> WeaponAbilities.canHeal(player, e))) {
            if (age < duration) e.addEffect(new MobEffectInstance(ModEffects.SANCTUARY.get(), STEP + 2, 0, true, false, true));
            if (age == 0 || age % HEAL_INTERVAL != 0 || HEALED.getOrDefault(e, 0L) > now) continue;
            HEALED.put(e, now + HEAL_INTERVAL);
            e.heal((float) AAConfig.weaponValue("sanctuary_healing"));
            SpellFx.around(level, ParticleTypes.HEART, e, 2, 0);
        }
        SpellFx.ring(level, ParticleTypes.END_ROD, center.add(0, 0.2, 0), radius, 24);
        SpellScheduler.schedule(STEP, () -> tick(player, level, center, age + STEP, duration));
    }
}
