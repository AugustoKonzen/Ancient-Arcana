package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.Element;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

/** Blocks like any shield, and remembers part of what it stopped. The energy belongs to the item. */
public final class AegisOfDawnItem extends ShieldItem implements ActiveAbility {
    private static final String ENERGY = "RadiantEnergy";

    public AegisOfDawnItem(Properties properties) { super(properties); }

    public static float energy(ItemStack stack) { return stack.getTag() == null ? 0 : stack.getTag().getFloat(ENERGY); }

    private static void setEnergy(ItemStack stack, float energy) {
        if (energy > 0) stack.getOrCreateTag().putFloat(ENERGY, energy);
        else stack.removeTagKey(ENERGY);
    }

    /** Called with the damage that was really blocked. */
    public static void store(ItemStack stack, float blocked) {
        float energy = energy(stack), max = (float) AAConfig.weaponValue("aegis_max_energy");
        if (blocked > 0 && energy < max) setEnergy(stack, Math.min(max, energy + blocked * (float) AAConfig.weaponValue("aegis_stored_fraction")));
    }

    @Override public String ability() { return "radiant_release"; }
    @Override public String keyHint() { return "key.shield"; }
    @Override public Object[] abilityArgs() { return new Object[]{AAConfig.weapon("radiant_release_range"), AAConfig.weapon("radiant_release_min_energy")}; }
    @Override public Object[] passiveArgs() { return new Object[]{ActiveAbility.percent("aegis_stored_fraction"), AAConfig.weapon("aegis_max_energy")}; }

    @Override
    public Component obstacle(ServerPlayer player, ItemStack stack) {
        return energy(stack) < AAConfig.weaponValue("radiant_release_min_energy") ? Component.translatable("message.ancientarcana.no_energy", AAConfig.weapon("radiant_release_min_energy")) : null;
    }

    @Override
    public void activate(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        float damage = WeaponAbilities.lightDamage(player, energy(stack));
        setEnergy(stack, 0);
        double range = AAConfig.weaponValue("radiant_release_range");
        Vec3 look = player.getLookAngle();
        for (LivingEntity e : Targeting.inCone(player, LivingEntity.class, range, 50, e -> WeaponAbilities.isEnemy(player, e))) {
            Targeting.hurt(player, Element.LIGHT, e, damage);
            double held = 1 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            if (held > 0) Targeting.push(e, look.multiply(1, 0, 1).normalize().scale(0.8 * held).add(0, 0.3 * held, 0));
        }
        SpellFx.cone(level, ParticleTypes.END_ROD, player.getEyePosition().add(0, -0.4, 0), look, 0.6, 0.6, 70);
        SpellFx.sound(level, player.position(), SoundEvents.BEACON_DEACTIVATE, 1.5f, 1.6f);
    }

    @Override public int getMaxDamage(ItemStack stack) { return 850; }
    @Override public boolean isValidRepairItem(ItemStack stack, ItemStack repair) { return repair.is(ModItems.RADIANT_CRYSTAL.get()); }
    @Override public boolean shouldCauseReequipAnimation(ItemStack old, ItemStack now, boolean slotChanged) { return slotChanged || !old.is(now.getItem()); }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("ability.ancientarcana.energy", String.format(Locale.ROOT, "%.1f", energy(stack)), AAConfig.weapon("aegis_max_energy")).withStyle(ChatFormatting.GOLD));
        describe(tooltip);
    }
}
