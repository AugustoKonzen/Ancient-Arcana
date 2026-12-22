package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.magic.SpellFx;
import com.google.common.collect.ImmutableMultimap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/** Two-handed hammer: slow and brutal. Slamming the ground needs both hands free. */
public final class EarthshatterItem extends ElementalWeaponItem {
    private static final UUID KNOCKBACK = UUID.fromString("c1f7ef0b-3a55-4d0b-a7b8-64d2a7a3f7c5");

    public EarthshatterItem(Properties properties) { super(Affinity.EARTH, 15, 0.8f, false, properties); }

    @Override
    protected Object[] descriptionArgs() { return new Object[]{AAConfig.weapon("earthshatter_slam_damage"), AAConfig.weapon("earthshatter_cooldown_seconds")}; }

    @Override
    protected void addModifiers(ImmutableMultimap.Builder<Attribute, AttributeModifier> builder) {
        builder.put(Attributes.ATTACK_KNOCKBACK, new AttributeModifier(KNOCKBACK, "Weapon modifier", 1.5, AttributeModifier.Operation.ADDITION));
    }

    @Override
    protected void onChargedHit(ServerLevel level, ItemStack stack, LivingEntity target, LivingEntity attacker) {
        dust(level, target, 10);
        SpellFx.sound(level, target.position(), SoundEvents.DEEPSLATE_BREAK, 1, 0.6f);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || !player.onGround()) return InteractionResultHolder.pass(stack);
        if (!player.getOffhandItem().isEmpty()) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.ancientarcana.two_handed"), true);
            return InteractionResultHolder.fail(stack);
        }
        player.getCooldowns().addCooldown(this, (int) (AAConfig.weaponValue("earthshatter_cooldown_seconds") * 20));
        if (level instanceof ServerLevel server) {
            double radius = AAConfig.weaponValue("earthshatter_slam_radius");
            for (LivingEntity enemy : enemiesAround(player, player, radius)) {
                if (!enemy.onGround()) continue;
                if (strike(player, enemy, AAConfig.weaponValue("earthshatter_slam_damage"))) Affinity.push(enemy, player, 0.7, 0.55);
                dust(server, enemy, 8);
            }
            BlockState ground = server.getBlockState(player.getOnPos());
            if (!ground.isAir()) for (double r = 1; r <= radius; r++) SpellFx.ring(server, new BlockParticleOption(ParticleTypes.BLOCK, ground), player.position().add(0, 0.1, 0), r, (int) (r * 12));
            SpellFx.sound(server, player.position(), SoundEvents.GENERIC_EXPLODE, 0.9f, 0.6f);
            stack.hurtAndBreak(2, player, p -> p.broadcastBreakEvent(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void dust(ServerLevel level, LivingEntity target, int count) {
        BlockPos below = target.getOnPos();
        BlockState state = level.getBlockState(below);
        if (!state.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), target.getX(), target.getY() + 0.1, target.getZ(), count, 0.4, 0.1, 0.4, 0.1);
    }
}
