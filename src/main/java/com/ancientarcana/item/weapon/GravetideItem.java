package com.ancientarcana.item.weapon;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.effect.CurseEffect;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.Spells;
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

/** Sword of the death knights. Its advantage over the cursed is applied by CombatEvents. */
public final class GravetideItem extends DarkWeaponItem {
    private static final double HALF_ANGLE = 40;

    public GravetideItem(Properties properties) { super("grave_command", 10, 1.6f, 2400, true, properties); }

    @Override public Component obstacle(ServerPlayer player, ItemStack stack) { return null; }
    @Override public Object[] abilityArgs() { return new Object[]{AAConfig.weapon("grave_command_damage"), AAConfig.weapon("grave_command_range"), AAConfig.weapon("grave_command_curse_seconds")}; }
    @Override public Object[] passiveArgs() { return new Object[]{ActiveAbility.percent("gravetide_curse_bonus")}; }

    @Override
    public void activate(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        double range = AAConfig.weaponValue("grave_command_range");
        float damage = WeaponAbilities.darkDamage(player, AAConfig.weaponValue("grave_command_damage"));
        int ticks = (int) (AAConfig.weaponValue("grave_command_curse_seconds") * 20);
        // As strong as the spell with no improvement at all.
        int amplifier = CurseEffect.amplifierFor((float) Spells.get(AncientArcana.id("curse")).param("damage_bonus"));
        for (LivingEntity e : Targeting.inCone(player, LivingEntity.class, range, HALF_ANGLE, e -> WeaponAbilities.isEnemy(player, e))) {
            Targeting.hurt(player, Element.DARKNESS, e, damage);
            if (e.isAlive()) e.addEffect(new MobEffectInstance(ModEffects.CURSE.get(), ticks, amplifier), player);
        }
        for (double r = 1.5; r <= range; r += 0.6) for (int angle = -40; angle <= 40; angle += 10) {
            Vec3 p = player.position().add(Vec3.directionFromRotation(0, player.getYRot() + angle).scale(r)).add(0, 0.3 + r * 0.1, 0);
            level.sendParticles(angle % 20 == 0 ? ParticleTypes.SOUL : ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0.1, 0.1, 0.1, 0.01);
        }
        SpellFx.sound(level, player.position(), SoundEvents.WITHER_SHOOT, 1, 0.5f);
        SpellFx.sound(level, player.position(), SoundEvents.SOUL_ESCAPE, 3, 0.6f);
    }
}
