package com.ancientarcana.spell.darkness;

import com.ancientarcana.entity.RaisedMinion;
import com.ancientarcana.entity.RaisedSkeleton;
import com.ancientarcana.entity.RaisedZombie;
import com.ancientarcana.entity.SpellVisual;
import com.ancientarcana.magic.Ground;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.SpellScheduler;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.OptionalDouble;

/** Spends every full hundred of mana to summon temporary undead allies. */
public final class RaiseDeadSpell extends Spell {
    public static final String SKELETON = "skeleton";
    public static final String ZOMBIE = "zombie";

    public RaiseDeadSpell() {
        super(define("raise_dead", School.DARKNESS, Element.DARKNESS).mana(1000, 100).cooldown(120).tree(2, 3)
                .requires("curse", "life_drain", "shadow_step", "soul_harvest")
                .item(Items.BONE, 32).item(Items.ROTTEN_FLESH, 32).item(Items.SOUL_SAND, 16).item(Items.SOUL_SOIL, 16)
                .item(Items.WITHER_ROSE, 8).item(Items.NETHER_STAR, 1)
                .param("duration_seconds", 60).param("circle_seconds", 1.5).param("range", 5)
                .param("minion_damage", 5).param("minion_health", 24).param("creative_summons", 10));
    }

    private int summons(SpellContext ctx) {
        if (ctx.creative()) return (int) ctx.param("creative_summons");
        double each = super.cost(ctx);
        // The epsilon hides rounding noise from discounted costs.
        return each <= 0 ? (int) ctx.param("creative_summons") : (int) Math.floor(ctx.magic().mana() / each + 1.0E-6);
    }

    /** Cost of everything that can be summoned now, never less than one creature. */
    @Override
    public double cost(SpellContext ctx) {
        return super.cost(ctx) * Math.max(1, summons(ctx));
    }

    @Override
    public int completionDelay(SpellContext ctx) {
        return ctx.ticks("circle_seconds");
    }

    @Override
    public boolean cast(SpellContext ctx) {
        ServerPlayer caster = ctx.caster();
        ServerLevel level = ctx.level();
        List<String> kinds = ctx.creative() ? List.of(SKELETON, ZOMBIE) : List.copyOf(ctx.magic().catalysts());
        if (kinds.isEmpty()) return SpellEngine.fail(caster, net.minecraft.network.chat.Component.translatable("message.ancientarcana.no_catalyst"));

        int count = summons(ctx);
        int delay = completionDelay(ctx);
        int lifetime = ctx.ticks("duration_seconds");
        float damage = ctx.powered("minion_damage");
        float health = ctx.powered("minion_health");
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count + level.random.nextDouble() * 0.3;
            double radius = 2 + level.random.nextDouble() * Math.max(0, ctx.param("range") - 2);
            Vec3 spot = findSpot(level, caster, angle, radius);
            String kind = kinds.get(level.random.nextInt(kinds.size()));
            level.addFreshEntity(SpellVisual.circle(level, spot, delay + 15));
            SpellScheduler.schedule(delay, () -> raise(level, caster, spot, kind, lifetime, damage, health));
        }
        if (!ctx.creative() && com.ancientarcana.config.AAConfig.CATALYST_EACH_CAST.get()) ctx.magic().catalysts().clear();
        SpellFx.sound(level, caster.position(), SoundEvents.EVOKER_PREPARE_SUMMON, 1.5f, 0.6f);
        return true;
    }

    private static Vec3 findSpot(ServerLevel level, ServerPlayer caster, double angle, double radius) {
        for (double r = radius; r >= 1; r -= 0.5) {
            double x = caster.getX() + Math.cos(angle) * r, z = caster.getZ() + Math.sin(angle) * r;
            OptionalDouble ground = Ground.find(level, x, caster.getY(), z, 3);
            if (ground.isPresent() && level.noCollision(new AABB(x - 0.3, ground.getAsDouble() + 0.05, z - 0.3, x + 0.3, ground.getAsDouble() + 1.95, z + 0.3))) {
                return new Vec3(x, ground.getAsDouble(), z);
            }
        }
        return caster.position();
    }

    private static void raise(ServerLevel level, ServerPlayer caster, Vec3 spot, String kind, int lifetime, float damage, float health) {
        Mob minion = kind.equals(SKELETON) ? new RaisedSkeleton(ModEntities.RAISED_SKELETON.get(), level) : new RaisedZombie(ModEntities.RAISED_ZOMBIE.get(), level);
        minion.moveTo(spot.x, spot.y, spot.z, caster.getYRot(), 0);
        ((RaisedMinion) minion).bind(caster, lifetime, damage, health);
        level.addFreshEntity(minion);
        SpellFx.around(level, ParticleTypes.SOUL, minion, 15, 0.05);
        SpellFx.around(level, ParticleTypes.LARGE_SMOKE, minion, 15, 0.02);
        SpellFx.sound(level, spot, SoundEvents.SOUL_ESCAPE, 2, 0.5f);
    }
}
