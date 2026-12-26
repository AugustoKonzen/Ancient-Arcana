package com.ancientarcana.event;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.effect.CorruptionEffect;
import com.ancientarcana.effect.CurseEffect;
import com.ancientarcana.effect.SoulFrailtyEffect;
import com.ancientarcana.enchantment.Decapitation;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.entity.RaisedMinion;
import com.ancientarcana.item.armor.ElementalArmorItem;
import com.ancientarcana.item.armor.NecromancerArmorItem;
import com.ancientarcana.item.armor.SeraphicArmorItem;
import com.ancientarcana.item.weapon.AegisOfDawnItem;
import com.ancientarcana.item.weapon.DarkWeaponItem;
import com.ancientarcana.item.weapon.GravetideItem;
import com.ancientarcana.item.weapon.SunbladeItem;
import com.ancientarcana.magic.*;
import com.ancientarcana.registry.ModAttributes;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.registry.ModTags;
import com.ancientarcana.spell.Spells;
import com.ancientarcana.spell.darkness.SoulHarvestSpell;
import com.ancientarcana.spell.light.GuardianAngelSpell;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Spell effects that react to damage, death and movement. */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID)
public final class CombatEvents {
    private CombatEvents() {}

    /** Shadow immunity, and no friendly fire between minions, their owner and the owner's pets. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent event) {
        boolean shadow = event.getEntity() instanceof ServerPlayer player && MagicCapability.get(player).dash != null
                && !event.getSource().is(DamageTypes.GENERIC_KILL);
        boolean friendlyFire = event.getSource().getEntity() instanceof RaisedMinion minion && minion.isAlly(event.getEntity());
        if (shadow || friendlyFire) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void applyCurse(LivingHurtEvent event) {
        MobEffectInstance curse = event.getEntity().getEffect(ModEffects.CURSE.get());
        if (curse != null) event.setAmount(event.getAmount() * CurseEffect.damageMultiplier(curse.getAmplifier()));
    }

    /** Only the type of the damage matters, never who caused it. */
    @SubscribeEvent
    public static void resistElements(LivingHurtEvent event) {
        double resistance = 0;
        if (event.getSource().is(ModTags.ELEMENTAL_DAMAGE)) resistance = ModAttributes.elementalResistance(event.getEntity());
        else if (event.getSource().is(ModTags.LIGHT_DAMAGE)) resistance = ModAttributes.lightResistance(event.getEntity());
        else if (event.getSource().is(ModTags.DARKNESS_DAMAGE)) resistance = ModAttributes.darknessResistance(event.getEntity());
        if (resistance != 0) event.setAmount((float) (event.getAmount() * (1 - resistance)));
    }

    /** What the Ancient Lich leaves on the soul. */
    @SubscribeEvent
    public static void openFrailSouls(LivingHurtEvent event) {
        MobEffectInstance frailty = event.getEntity().getEffect(ModEffects.SOUL_FRAILTY.get());
        if (frailty != null && event.getSource().is(ModTags.DARKNESS_DAMAGE)) event.setAmount(event.getAmount() * SoulFrailtyEffect.damageMultiplier(frailty.getAmplifier()));
    }

    /** Gravetide, only for charged blows given with it to the cursed. */
    @SubscribeEvent
    public static void judgeCursed(LivingHurtEvent event) {
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK) || !(event.getSource().getDirectEntity() instanceof Player player)) return;
        if (!(player.getMainHandItem().getItem() instanceof GravetideItem) || !DarkWeaponItem.isCharged(player) || !event.getEntity().hasEffect(ModEffects.CURSE.get())) return;
        event.setAmount((float) (event.getAmount() * (1 + AAConfig.weaponValue("gravetide_curse_bonus"))));
    }

    /** The Sunblade, only for the blows given with it. */
    @SubscribeEvent
    public static void smiteUndead(LivingHurtEvent event) {
        DamageSource source = event.getSource();
        if (event.getEntity().getMobType() != MobType.UNDEAD || !(source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK))) return;
        if (!(source.getDirectEntity() instanceof LivingEntity attacker) || !(attacker.getMainHandItem().getItem() instanceof SunbladeItem)) return;
        event.setAmount((float) (event.getAmount() * (1 + AAConfig.weaponValue("sunblade_undead_bonus"))));
    }

    /** Area of the Dawncaller. */
    @SubscribeEvent
    public static void shelter(LivingHurtEvent event) {
        if (!event.getEntity().hasEffect(ModEffects.SANCTUARY.get()) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setAmount((float) (event.getAmount() * (1 - AAConfig.weaponValue("sanctuary_damage_reduction"))));
    }

    @SubscribeEvent
    public static void corruptHealing(LivingHealEvent event) {
        MobEffectInstance corruption = event.getEntity().getEffect(ModEffects.CORRUPTION.get());
        if (corruption != null) event.setAmount(event.getAmount() * CorruptionEffect.healingMultiplier(corruption.getAmplifier()));
    }

    /** Last, when nobody else can change how much was blocked. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void storeEnergy(ShieldBlockEvent event) {
        ItemStack shield = event.getEntity().getUseItem();
        if (!event.getEntity().level().isClientSide && shield.getItem() instanceof AegisOfDawnItem) AegisOfDawnItem.store(shield, event.getBlockedDamage());
    }

    /** Divine Shield absorbs damage before armor, after every other modifier. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void absorbWithShield(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        PlayerMagic magic = MagicCapability.get(player);
        if (magic.shield() <= 0 || !player.hasEffect(ModEffects.DIVINE_SHIELD.get())) return;
        float absorbed = Math.min(magic.shield(), event.getAmount());
        magic.setShield(magic.shield() - absorbed);
        SpellFx.around(player.serverLevel(), ParticleTypes.END_ROD, player, 12, 0.08);
        if (magic.shield() <= 0) {
            player.removeEffect(ModEffects.DIVINE_SHIELD.get());
            SpellFx.sound(player.serverLevel(), player.position(), SoundEvents.GLASS_BREAK, 1, 0.8f);
        } else {
            SpellFx.sound(player.serverLevel(), player.position(), SoundEvents.AMETHYST_BLOCK_HIT, 1, 1.4f);
        }
        if (absorbed >= event.getAmount()) event.setCanceled(true);
        else event.setAmount(event.getAmount() - absorbed);
        SpellEngine.sync(player);
    }

    /** Guardian Angel intercepts the final damage value when it would be fatal. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void preventDeath(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() < player.getHealth()) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !player.hasEffect(ModEffects.GUARDIAN_ANGEL.get())) return;
        event.setCanceled(true);
        ((GuardianAngelSpell) Spells.get(AncientArcana.id("guardian_angel"))).rescue(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        SoulHarvestSpell.harvest(event.getEntity());
        if (event.getEntity() instanceof ServerPlayer player) {
            MagicCapability.get(player).dash = null;
            SpellEngine.endChannel(player);
        }
    }

    @SubscribeEvent
    public static void dropHead(LivingDropsEvent event) {
        LivingEntity victim = event.getEntity();
        if (!victim.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        ItemStack head = Decapitation.roll(victim, event.getSource(), victim.getRandom());
        if (!head.isEmpty()) event.getDrops().add(new ItemEntity(victim.level(), victim.getX(), victim.getY(), victim.getZ(), head));
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        PlayerMagic magic = MagicCapability.get(player);
        if (magic.fallGuard <= 0) return;
        magic.fallGuard = 0;
        event.setCanceled(true);
    }

    /** Elemental Agility and its counterparts. */
    @SubscribeEvent
    public static void softenFall(LivingFallEvent event) {
        String bonus = ElementalArmorItem.isWearing(event.getEntity(), ArmorItem.Type.BOOTS) ? "boots_fall_damage_reduction"
                : SeraphicArmorItem.isWearing(event.getEntity(), ArmorItem.Type.BOOTS) ? "seraphic_boots_fall_damage_reduction"
                : NecromancerArmorItem.isWearing(event.getEntity(), ArmorItem.Type.BOOTS) ? "necromancer_boots_fall_damage_reduction" : null;
        if (bonus == null) return;
        event.setDamageMultiplier((float) (event.getDamageMultiplier() * Math.max(0, 1 - AAConfig.armorValue(bonus))));
    }

    /** Golems and minions of the same owner leave each other alone. */
    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity target = event.getNewTarget();
        if (event.getEntity() instanceof AbstractGolem && target instanceof RaisedMinion
                || event.getEntity() instanceof RaisedMinion minion && minion.isAlly(target)) event.setCanceled(true);
    }

    // ------------------------------------------------------------------ frozen entities

    @SubscribeEvent
    public static void holdFrozen(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (!entity.hasEffect(ModEffects.FROZEN.get())) return;
        // Gravity still applies so that frozen creatures do not hover.
        entity.setDeltaMovement(new Vec3(0, Math.min(0, entity.getDeltaMovement().y), 0));
        entity.setJumping(false);
    }

    @SubscribeEvent
    public static void blockFrozenJump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity().hasEffect(ModEffects.FROZEN.get())) event.getEntity().setDeltaMovement(Vec3.ZERO);
    }

    @SubscribeEvent
    public static void blockFrozenTeleport(EntityTeleportEvent.EnderEntity event) {
        if (event.getEntityLiving().hasEffect(ModEffects.FROZEN.get())) event.setCanceled(true);
    }
}
