package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Sword of the paladins. Its advantage over the undead is applied by CombatEvents. */
public final class SunbladeItem extends LightWeaponItem {
    public SunbladeItem(Properties properties) { super("solar_nova", 10, 1.6f, 2400, true, properties); }

    @Override public Component obstacle(ServerPlayer player, ItemStack stack) { return null; }
    @Override public Object[] abilityArgs() { return new Object[]{AAConfig.weapon("solar_nova_damage"), AAConfig.weapon("solar_nova_healing"), AAConfig.weapon("solar_nova_radius")}; }
    @Override public Object[] passiveArgs() { return new Object[]{ActiveAbility.percent("sunblade_undead_bonus")}; }

    @Override
    public void activate(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        double radius = AAConfig.weaponValue("solar_nova_radius");
        float damage = WeaponAbilities.lightDamage(player, AAConfig.weaponValue("solar_nova_damage"));
        for (LivingEntity e : WeaponAbilities.around(player, player.position(), radius, e -> e == player || player.hasLineOfSight(e))) {
            if (WeaponAbilities.canHeal(player, e)) {
                e.heal((float) AAConfig.weaponValue("solar_nova_healing"));
                SpellFx.around(level, ParticleTypes.HEART, e, 4, 0);
            } else if (WeaponAbilities.isEnemy(player, e)) Targeting.hurt(player, Element.LIGHT, e, damage);
        }
        for (double r = 1; r <= radius; r += 1) SpellFx.ring(level, ParticleTypes.END_ROD, player.position().add(0, 0.6, 0), r, (int) (r * 9));
        level.sendParticles(ParticleTypes.FLASH, player.getX(), player.getY(0.5), player.getZ(), 1, 0, 0, 0, 0);
        SpellFx.sound(level, player.position(), SoundEvents.BEACON_ACTIVATE, 1.5f, 1.7f);
    }
}
