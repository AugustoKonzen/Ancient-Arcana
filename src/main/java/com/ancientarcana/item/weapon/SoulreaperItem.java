package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Scythe for both hands. It takes part of the life of whoever holds it, and gives back some of what it reaps. */
public final class SoulreaperItem extends DarkWeaponItem {
    private static final UUID TOLL = UUID.fromString("5b0f6a52-7d0c-4a51-9a53-0c7f0e6d9b11");
    private static final double HALF_ANGLE = 65;

    public SoulreaperItem(Properties properties) { super("soul_cleave", 14, 1, 2500, true, properties); }

    @Override protected boolean ignoresOffHand() { return true; }
    @Override public Component obstacle(ServerPlayer player, ItemStack stack) { return null; }
    @Override public Object[] abilityArgs() {
        return new Object[]{AAConfig.weapon("soul_cleave_damage"), AAConfig.weapon("soul_cleave_range"), ActiveAbility.percent("soul_cleave_life_steal"), AAConfig.weapon("soul_cleave_max_healing")};
    }
    @Override public Object[] passiveArgs() { return new Object[]{ActiveAbility.percent("soulreaper_life_steal"), AAConfig.weapon("soulreaper_max_healing")}; }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        Multimap<Attribute, AttributeModifier> basic = super.getDefaultAttributeModifiers(slot);
        if (slot != EquipmentSlot.MAINHAND) return basic;
        return ImmutableMultimap.<Attribute, AttributeModifier>builder().putAll(basic)
                .put(Attributes.MAX_HEALTH, new AttributeModifier(TOLL, "Toll of the reaper", -AAConfig.weaponOrDefault("soulreaper_health_toll"), AttributeModifier.Operation.MULTIPLY_TOTAL)).build();
    }

    @Override
    protected void onChargedBlow(ServerPlayer player, LivingEntity target, float lost) {
        if (Targeting.canHarm(player, target) || !target.isAlive() && !WeaponAbilities.isAlly(player, target)) steal(player, target, lost, "soulreaper_life_steal", "soulreaper_max_healing");
    }

    private static void steal(ServerPlayer player, LivingEntity from, float lost, String fraction, String most) {
        float healing = (float) Math.min(AAConfig.weaponValue(most), lost * AAConfig.weaponValue(fraction));
        if (healing <= 0) return;
        player.heal(healing);
        SpellFx.line(player.serverLevel(), ParticleTypes.SOUL, from.getBoundingBox().getCenter(), player.getBoundingBox().getCenter(), 0.6);
    }

    @Override
    public void activate(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        double range = AAConfig.weaponValue("soul_cleave_range");
        float damage = WeaponAbilities.darkDamage(player, AAConfig.weaponValue("soul_cleave_damage")), lost = 0;
        LivingEntity last = null;
        for (LivingEntity e : Targeting.inCone(player, LivingEntity.class, range, HALF_ANGLE, e -> WeaponAbilities.isEnemy(player, e))) {
            float before = e.getHealth();
            Targeting.hurt(player, Element.DARKNESS, e, damage);
            lost += Math.max(0, before - e.getHealth());
            last = e;
        }
        if (last != null) steal(player, last, lost, "soul_cleave_life_steal", "soul_cleave_max_healing");
        for (double r = 1.5; r <= range; r += 0.7) for (int angle = -60; angle <= 60; angle += 8) {
            Vec3 p = player.position().add(Vec3.directionFromRotation(0, player.getYRot() + angle).scale(r)).add(0, 1, 0);
            level.sendParticles(r > range - 1 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
        }
        SpellFx.sound(level, player.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.4f);
        SpellFx.sound(level, player.position(), SoundEvents.SOUL_ESCAPE, 3, 0.8f);
    }
}
