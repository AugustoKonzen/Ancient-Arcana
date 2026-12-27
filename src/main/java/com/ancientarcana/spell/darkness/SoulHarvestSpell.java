package com.ancientarcana.spell.darkness;

import com.ancientarcana.entity.ArcaneEcho;
import com.ancientarcana.entity.DarkCreature;
import com.ancientarcana.entity.SpectralWarrior;
import com.ancientarcana.magic.Hostility;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.MagicStats;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;

import java.util.UUID;

/** Marks nearby hostiles; a marked creature returns mana to the caster when it dies. */
public final class SoulHarvestSpell extends Spell {
    private static final String OWNER = "ancientarcana.soul_owner";
    private static final String MANA = "ancientarcana.soul_mana";

    public SoulHarvestSpell() {
        super(define("soul_harvest", School.DARKNESS, Element.DARKNESS).mana(650, 120).cooldown(15).tree(1, 2).requires("life_drain")
                .item(Items.SOUL_SAND, 16).item(Items.SOUL_SOIL, 16).item(Items.BONE, 8).item(Items.WITHER_ROSE, 4).item(Items.GHAST_TEAR, 1)
                .param("range", 16).param("duration_seconds", 20).param("mana_per_soul", 30));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        ServerPlayer caster = ctx.caster();
        double radius = ctx.ranged("range");
        for (LivingEntity target : ctx.level().getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(radius),
                e -> e.distanceTo(caster) <= radius && Targeting.canHarm(caster, e) && Hostility.isEnemyOf(e, caster) && !isSoulless(e))) {
            target.getPersistentData().putUUID(OWNER, caster.getUUID());
            target.getPersistentData().putFloat(MANA, ctx.powered("mana_per_soul"));
            target.addEffect(new MobEffectInstance(ModEffects.SOUL_MARK.get(), ctx.ticks("duration_seconds"), 0, false, true, true), caster);
            SpellFx.around(ctx.level(), ParticleTypes.SCULK_SOUL, target, 6, 0.02);
        }
        SpellFx.ring(ctx.level(), ParticleTypes.SOUL_FIRE_FLAME, caster.position().add(0, 0.2, 0), radius, 90);
        SpellFx.ring(ctx.level(), ParticleTypes.SOUL, caster.position().add(0, 0.4, 0), radius / 2, 40);
        SpellFx.sound(ctx.level(), caster.position(), SoundEvents.SOUL_ESCAPE, 3, 0.7f);
        return true;
    }

    /** Creatures called for a moment have no soul to give, or they could be called for it. */
    private static boolean isSoulless(LivingEntity entity) { return entity instanceof SpectralWarrior || entity instanceof DarkCreature creature && creature.isSpectral() || entity instanceof ArcaneEcho; }

    /** Releases the soul of a dying marked entity. The mark is erased, so it can only pay once. */
    public static void harvest(LivingEntity dead) {
        var data = dead.getPersistentData();
        if (!(dead.level() instanceof ServerLevel level) || !data.hasUUID(OWNER)) return;
        UUID ownerId = data.getUUID(OWNER);
        float mana = data.getFloat(MANA);
        data.remove(OWNER);
        data.remove(MANA);
        if (!dead.hasEffect(ModEffects.SOUL_MARK.get())) return;
        // The soul only reaches a caster in the same dimension.
        if (!(level.getPlayerByUUID(ownerId) instanceof ServerPlayer owner) || !owner.isAlive()) return;
        PlayerMagic magic = MagicCapability.get(owner);
        magic.setMana(Math.min(MagicStats.maxMana(owner, magic), magic.mana() + mana));
        SpellFx.line(level, ParticleTypes.SOUL, dead.getBoundingBox().getCenter(), owner.getBoundingBox().getCenter(), 0.5);
        SpellFx.sound(level, owner.position(), SoundEvents.SOUL_ESCAPE, 2, 1.2f);
    }
}
