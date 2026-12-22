package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.google.common.collect.ImmutableMultimap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;

import java.util.Comparator;
import java.util.UUID;

/** Spear: reaches further, and its blows jump to other enemies. */
public final class StormcallerItem extends ElementalWeaponItem {
    private static final UUID REACH = UUID.fromString("0e2f8d3c-7a86-4d0b-b0d0-2c7f3b1f9e64");

    public StormcallerItem(Properties properties) { super(Affinity.LIGHTNING, 8, 1.2f, false, properties); }

    @Override
    protected Object[] descriptionArgs() {
        return new Object[]{AAConfig.weapon("stormcaller_arc_targets"), AAConfig.weapon("stormcaller_thrust_damage"), AAConfig.weapon("stormcaller_cooldown_seconds")};
    }

    @Override
    protected void addModifiers(ImmutableMultimap.Builder<Attribute, AttributeModifier> builder) {
        builder.put(ForgeMod.ENTITY_REACH.get(), new AttributeModifier(REACH, "Weapon modifier", 1.5, AttributeModifier.Operation.ADDITION));
    }

    @Override
    protected void onChargedHit(ServerLevel level, ItemStack stack, LivingEntity target, LivingEntity attacker) {
        Vec3 from = target.getBoundingBox().getCenter();
        enemiesAround(attacker, target, 5).stream().filter(e -> e != target).sorted(Comparator.comparingDouble(e -> e.distanceToSqr(target)))
                .limit((long) AAConfig.weaponValue("stormcaller_arc_targets")).forEach(e -> {
                    SpellFx.arc(level, ParticleTypes.ELECTRIC_SPARK, from, e.getBoundingBox().getCenter());
                    strike(attacker, e, AAConfig.weaponValue("stormcaller_arc_damage"));
                });
        SpellFx.around(level, ParticleTypes.ELECTRIC_SPARK, target, 10, 0.2);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        player.getCooldowns().addCooldown(this, (int) (AAConfig.weaponValue("stormcaller_cooldown_seconds") * 20));
        if (level instanceof ServerLevel server) {
            Vec3 eye = player.getEyePosition(), end = Targeting.sightEnd(player, AAConfig.weaponValue("stormcaller_thrust_range"));
            // Aimed on purpose, so anything that may be harmed is hit.
            for (LivingEntity target : Targeting.alongLine(level, eye, end, 0.4, e -> Targeting.canHarm(player, e))) {
                strike(player, target, AAConfig.weaponValue("stormcaller_thrust_damage"));
            }
            SpellFx.arc(server, ParticleTypes.ELECTRIC_SPARK, eye.add(0, -0.4, 0).add(player.getLookAngle()), end);
            SpellFx.sound(server, player.position(), SoundEvents.TRIDENT_THUNDER, 0.5f, 1.8f);
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
