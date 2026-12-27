package com.ancientarcana.event;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.item.armor.ArcaneArmorItem;
import com.ancientarcana.item.armor.ArcaneArmorItem.Tier;
import com.ancientarcana.item.weapon.DarkWeaponItem;
import com.ancientarcana.item.weapon.GodslayerItem;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What the Godslayer and the armors of the Arcane Beyond do while damage is being dealt, and the powers of the full Transcendent Armor. */
@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID)
public final class EndgameEvents {
    /** Nobody becomes immune, whatever the config or other mods say. */
    private static final double MOST = 0.9;

    private EndgameEvents() {}

    /** The void and the commands go through; so does hunger, which is not a blow. */
    private static boolean isBlow(DamageSource source) { return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !source.is(DamageTypes.STARVE); }

    // ------------------------------------------------------------------ damage

    /** Of every damage. Magic Resistance multiplies what is left, see CombatEvents. */
    @SubscribeEvent
    public static void transcend(LivingHurtEvent event) {
        double reduction = Math.min(MOST, ArcaneArmorItem.worn(event.getEntity(), ArcaneArmorItem.DAMAGE));
        if (reduction > 0 && isBlow(event.getSource())) event.setAmount((float) (event.getAmount() * (1 - reduction)));
    }

    @SubscribeEvent
    public static void softenFall(LivingFallEvent event) {
        double reduction = Math.min(1, ArcaneArmorItem.worn(event.getEntity(), ArcaneArmorItem.FALL));
        if (reduction > 0) event.setDamageMultiplier((float) (event.getDamageMultiplier() * (1 - reduction)));
    }

    /**
     * Arcane Supremacy. The game is about to apply the armor of the target, so the blow is raised to what, after all of that armor,
     * leaves the damage of half of it. Resistance, enchantments and absorption come later and notice nothing.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pierce(LivingHurtEvent event) {
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK) || !(event.getSource().getDirectEntity() instanceof Player player)) return;
        if (!(player.getMainHandItem().getItem() instanceof GodslayerItem) || !DarkWeaponItem.isCharged(player)) return;
        event.setAmount(pierced(event.getAmount(), event.getEntity(), Mth.clamp(AAConfig.weaponValue("godslayer_armor_penetration"), 0, 1)));
    }

    /** @param ignored fraction of what the armor would absorb */
    public static float pierced(float amount, LivingEntity target, double ignored) {
        float armor = target.getArmorValue(), toughness = (float) target.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        if (armor <= 0 || amount <= 0 || !Float.isFinite(amount)) return amount;
        float absorbed = amount - CombatRules.getDamageAfterAbsorb(amount, armor, toughness), wanted = (float) (amount - absorbed * (1 - ignored));
        // More damage never leaves less, and armor never absorbs more than four fifths.
        float low = amount, high = amount * 5;
        for (int i = 0; i < 30; i++) {
            float middle = (low + high) / 2;
            if (CombatRules.getDamageAfterAbsorb(middle, armor, toughness) < wanted) low = middle;
            else high = middle;
        }
        return high;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void disturbWard(LivingHurtEvent event) {
        if (event.getAmount() > 0 && event.getEntity() instanceof ServerPlayer player) MagicCapability.get(player).wardRest = (int) (AAConfig.armorValue("transcendent_ward_delay_seconds") * 20);
    }

    /** Ascendant Ward: after the golden hearts of the game, which belong to somebody else, and before life itself. */
    @SubscribeEvent
    public static void ward(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0 || !isBlow(event.getSource())) return;
        PlayerMagic magic = MagicCapability.get(player);
        if (magic.ward() <= 0) return;
        float absorbed = Math.min(magic.ward(), event.getAmount());
        magic.setWard(magic.ward() - absorbed);
        event.setAmount(event.getAmount() - absorbed);
        SpellFx.around(player.serverLevel(), ParticleTypes.ENCHANTED_HIT, player, 8, 0.1);
        if (magic.ward() <= 0) SpellFx.sound(player.serverLevel(), player.position(), SoundEvents.GLASS_BREAK, 1, 0.6f);
        SpellEngine.sync(player);
    }

    // ------------------------------------------------------------------ Ascendant

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        PlayerMagic magic = MagicCapability.get(player);
        boolean ascendant = player.isAlive() && ArcaneArmorItem.isFullSet(player, Tier.TRANSCENDENT);
        fly(player, magic, ascendant);
        if (!ascendant) {
            if (magic.ward() > 0) {
                magic.setWard(0);
                SpellEngine.sync(player);
            }
            return;
        }
        if (magic.wardRest > 0) magic.wardRest--;
        if (player.tickCount % 20 != 0) return;
        if (player.getHealth() < player.getMaxHealth()) player.heal((float) Tier.TRANSCENDENT.set(ArcaneArmorItem.HEALING));
        float most = (float) Tier.TRANSCENDENT.set(ArcaneArmorItem.WARD);
        if (magic.ward() > most || magic.wardRest == 0 && magic.ward() < most) {
            magic.setWard(Math.min(most, magic.ward() + (float) AAConfig.armorValue("transcendent_ward_per_second")));
            SpellEngine.sync(player);
        }
    }

    /** Arcane Flight. Whoever could already fly for another reason keeps doing it, and only what was given here is taken back. */
    private static void fly(ServerPlayer player, PlayerMagic magic, boolean ascendant) {
        var abilities = player.getAbilities();
        boolean byNature = player.isCreative() || player.isSpectator();
        if (magic.flight && byNature) magic.flight = false;
        if (ascendant && !byNature && !abilities.mayfly) {
            abilities.mayfly = magic.flight = true;
            player.onUpdateAbilities();
            SpellFx.around(player.serverLevel(), ParticleTypes.END_ROD, player, 20, 0.1);
            SpellFx.sound(player.serverLevel(), player.position(), SoundEvents.BEACON_POWER_SELECT, 0.7f, 1.4f);
            SpellEngine.sync(player);
        } else if (!ascendant && magic.flight) {
            magic.flight = false;
            abilities.mayfly = abilities.flying = false;
            player.onUpdateAbilities();
            SpellEngine.sync(player);
        }
        if (magic.flight && abilities.flying && player.tickCount % 3 == 0) {
            player.serverLevel().sendParticles(player.tickCount % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.WITCH, player.getX(), player.getY() + 0.1, player.getZ(), 1, 0.25, 0.05, 0.25, 0.01);
        }
    }
}
