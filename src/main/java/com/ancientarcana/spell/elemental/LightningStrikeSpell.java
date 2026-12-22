package com.ancientarcana.spell.elemental;

import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import com.ancientarcana.spell.SpellMessages;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

/** Calls a harmless-to-terrain bolt on the aimed block or entity. It transforms creatures as natural lightning does. */
public final class LightningStrikeSpell extends Spell {
    public LightningStrikeSpell() {
        super(define("lightning_strike", School.ELEMENTAL, Element.LIGHTNING).mana(550, 100).cooldown(7).tree(4, 0)
                .item(Items.COPPER_INGOT, 16).item(Items.REDSTONE, 8).item(Items.AMETHYST_SHARD, 4).item(Items.LIGHTNING_ROD, 1)
                .param("damage", 18).param("range", 40).param("strike_radius", 1.5));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        ServerPlayer caster = ctx.caster();
        double range = ctx.ranged("range");
        LivingEntity aimed = Targeting.inSight(caster, range, e -> Targeting.canHarm(caster, e));
        Vec3 pos;
        if (aimed != null) {
            pos = aimed.position();
        } else {
            BlockHitResult hit = Targeting.clipBlocks(caster, ctx.eye(), ctx.eye().add(ctx.look().scale(range)));
            if (hit.getType() == HitResult.Type.MISS) return SpellEngine.fail(caster, SpellMessages.noTarget());
            pos = hit.getLocation();
        }
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(ctx.level());
        if (bolt != null) {
            bolt.moveTo(pos);
            bolt.setVisualOnly(true); // no fire and no vanilla lightning damage
            ctx.level().addFreshEntity(bolt);
        }
        double radius = ctx.param("strike_radius");
        for (LivingEntity target : ctx.level().getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(radius, 0.5, radius).expandTowards(0, 2, 0),
                e -> Targeting.canHarm(caster, e))) {
            if (bolt == null || !transform(caster, bolt, target)) Targeting.hurt(caster, element(), target, ctx.powered("damage"));
        }
        ctx.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y + 0.5, pos.z, 50, 0.6, 0.8, 0.6, 0.4);
        return true;
    }

    /**
     * Changes the creatures that natural lightning changes. The full damage would kill most of them, so they are spared
     * it: a creeper only takes that of a natural bolt, and once charged it is hurt like any other.
     */
    private boolean transform(ServerPlayer caster, LightningBolt bolt, LivingEntity target) {
        boolean creeper = target instanceof Creeper c && !c.isPowered();
        if (!creeper && !(target instanceof Villager || target instanceof Pig || target instanceof MushroomCow)) return false;
        if (ForgeEventFactory.onEntityStruckByLightning(target, bolt)) return false;
        float natural = bolt.getDamage();
        int fire = target.getRemainingFireTicks();
        bolt.setDamage(0);
        target.thunderHit(caster.serverLevel(), bolt);
        target.setRemainingFireTicks(fire); // the spell never sets anything on fire
        if (creeper) Targeting.hurt(caster, element(), target, natural);
        // In peaceful, pigs and villagers stay as they are.
        return creeper || target instanceof MushroomCow || target.isRemoved();
    }
}
