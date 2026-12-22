package com.ancientarcana.spell.elemental;

import com.ancientarcana.magic.Hostility;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import com.ancientarcana.spell.SpellMessages;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Electric discharge jumping between different enemies with decreasing damage. */
public final class ChainLightningSpell extends Spell {
    public ChainLightningSpell() {
        super(define("chain_lightning", School.ELEMENTAL, Element.LIGHTNING).mana(750, 160).cooldown(10).tree(4, 1).requires("lightning_strike")
                .item(Items.COPPER_INGOT, 32).item(Items.REDSTONE, 16).item(Items.AMETHYST_SHARD, 8).item(Items.LIGHTNING_ROD, 4).item(Items.DIAMOND, 1)
                .param("damage", 20).param("range", 24).param("jump_range", 8).param("max_jumps", 6).param("jump_damage_multiplier", 0.8));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        ServerPlayer caster = ctx.caster();
        LivingEntity target = Targeting.inSight(caster, ctx.ranged("range"), e -> Targeting.canHarm(caster, e));
        if (target == null) return SpellEngine.fail(caster, SpellMessages.noTarget());

        float damage = ctx.powered("damage");
        double jumpRange = ctx.ranged("jump_range");
        Set<UUID> visited = new HashSet<>();
        Vec3 from = ctx.eye().add(0, -0.3, 0);
        for (int jump = 0; target != null && jump <= (int) ctx.param("max_jumps"); jump++) {
            visited.add(target.getUUID());
            LivingEntity current = target;
            Vec3 center = current.getBoundingBox().getCenter();
            SpellFx.arc(ctx.level(), ParticleTypes.ELECTRIC_SPARK, from, center);
            Targeting.hurt(caster, element(), current, damage);
            damage *= (float) ctx.param("jump_damage_multiplier");
            from = center;
            // Jumps prefer real threats: passive creatures and villagers are never chained to.
            target = ctx.level().getEntitiesOfClass(LivingEntity.class, current.getBoundingBox().inflate(jumpRange),
                            e -> !visited.contains(e.getUUID()) && Targeting.canHarm(caster, e) && Hostility.isEnemyOf(e, caster)
                                    && e.distanceTo(current) <= jumpRange && current.hasLineOfSight(e))
                    .stream().min(Comparator.comparingDouble(current::distanceToSqr)).orElse(null);
        }
        SpellFx.sound(ctx.level(), caster.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8f, 1.5f);
        return true;
    }
}
