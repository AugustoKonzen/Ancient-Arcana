package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.magic.SpellFx;
import com.google.common.collect.ImmutableMultimap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Katana: very fast, light on the feet, and able to dash. */
public final class GaleEdgeItem extends ElementalWeaponItem {
    private static final UUID SPEED = UUID.fromString("5b0a6d0e-52c1-4b7c-8f0a-9f1f2f6f7a31");

    public GaleEdgeItem(Properties properties) { super(Affinity.AIR, 6, 2.6f, true, properties); }

    @Override protected Object[] descriptionArgs() { return new Object[]{AAConfig.weapon("gale_edge_cooldown_seconds")}; }

    @Override
    protected void addModifiers(ImmutableMultimap.Builder<Attribute, AttributeModifier> builder) {
        builder.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(SPEED, "Weapon modifier", 0.15, AttributeModifier.Operation.MULTIPLY_BASE));
    }

    /** Each blow shortens the wait for the next dash. */
    @Override
    protected void onChargedHit(ServerLevel level, ItemStack stack, LivingEntity target, LivingEntity attacker) {
        SpellFx.around(level, ParticleTypes.CLOUD, target, 5, 0.05);
        if (attacker instanceof Player player && player.getCooldowns().getCooldownPercent(this, 0) < 0.5f) player.getCooldowns().removeCooldown(this);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || player.isPassenger()) return InteractionResultHolder.pass(stack);
        // Both sides move the player, so the dash feels immediate.
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, player.getYRot()) : flat.normalize();
        player.setDeltaMovement(flat.scale(AAConfig.weaponValue("gale_edge_dash_speed")).add(0, player.onGround() ? 0.25 : 0.35, 0));
        player.resetFallDistance();
        player.getCooldowns().addCooldown(this, (int) (AAConfig.weaponValue("gale_edge_cooldown_seconds") * 20));
        level.playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1, 1.6f);
        if (level instanceof ServerLevel server) {
            SpellFx.around(server, ParticleTypes.CLOUD, player, 14, 0.06);
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
