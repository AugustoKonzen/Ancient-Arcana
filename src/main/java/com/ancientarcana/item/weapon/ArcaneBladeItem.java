package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.EnergyWave;
import com.ancientarcana.magic.MagicStats;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/** The Arcanium and the Aetherium Blade: their ability is a wave of a certain length and width, which walls stop. */
public final class ArcaneBladeItem extends ArcaneWeaponItem {
    private static final double HEIGHT = 2.4;

    public ArcaneBladeItem(Supplier<Item> material, String name, String ability, int damage, float speed, int durability, Properties properties) { super(material, name, ability, damage, speed, durability, properties); }

    @Override public Component obstacle(ServerPlayer player, ItemStack stack) { return null; }
    @Override public Object[] abilityArgs() { return new Object[]{AAConfig.weapon(ability() + "_damage"), AAConfig.weapon(ability() + "_range"), AAConfig.weapon(ability() + "_width")}; }
    @Override public Object[] passiveArgs() { return new Object[]{spellPowerText()}; }

    @Override
    public void activate(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        double range = AAConfig.weaponValue(ability() + "_range"), width = AAConfig.weaponValue(ability() + "_width");
        // As with the other weapons, the armor strengthens the ability, and what the blade gives is only for spells.
        float damage = (float) (AAConfig.weaponValue(ability() + "_damage") * (1 + MagicStats.arcanePower(player, School.ELEMENTAL)));
        Vec3 from = player.getEyePosition().add(0, -0.4, 0);
        EnergyWave wave = new EnergyWave(level, from, player.getLookAngle(), width, HEIGHT);
        for (LivingEntity e : wave.advance(range, e -> WeaponAbilities.isEnemy(player, e))) Targeting.hurt(player, Element.ARCANE, e, damage);
        for (double d = 1; d <= range; d += 0.8) for (double u = -1; u <= 1; u += 0.25) {
            // Curved, the ends behind the middle, and only as far as it went.
            Vec3 p = wave.at(d - u * u * 0.8, u * width / 2, 0);
            if (wave.reaches(u, d)) level.sendParticles(Math.abs(u) > 0.8 ? ParticleTypes.WITCH : ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.01);
        }
        SpellFx.sound(level, player.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.6f);
        SpellFx.sound(level, player.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 1.4f);
    }
}
