package com.ancientarcana.spell.elemental;

import com.ancientarcana.magic.Ground;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.OptionalDouble;

/** Area slam hitting everything that touches the ground. */
public final class EarthquakeSpell extends Spell {
    public EarthquakeSpell() {
        super(define("earthquake", School.ELEMENTAL, Element.EARTH).mana(650, 140).cooldown(12).tree(3, 1).requires("stone_spike")
                .item(Items.DEEPSLATE, 32).item(Items.OBSIDIAN, 16).item(Items.IRON_BLOCK, 8).item(Items.POINTED_DRIPSTONE, 4)
                .param("damage", 16).param("range", 10).param("launch_strength", 0.9));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        ServerPlayer caster = ctx.caster();
        ServerLevel level = ctx.level();
        double radius = ctx.ranged("range");
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(radius, 3, radius),
                e -> e.onGround() && e.distanceTo(caster) <= radius && Targeting.canHarm(caster, e))) {
            Targeting.hurt(caster, element(), target, ctx.powered("damage"));
            Targeting.push(target, new Vec3(0, ctx.param("launch_strength"), 0));
        }
        for (double r = 1.5; r <= radius; r += 1.5) {
            int points = (int) (r * 5);
            for (int i = 0; i < points; i++) {
                double a = Math.PI * 2 * i / points;
                double x = caster.getX() + Math.cos(a) * r, z = caster.getZ() + Math.sin(a) * r;
                OptionalDouble ground = Ground.find(level, x, caster.getY(), z, 3);
                if (ground.isEmpty()) continue;
                BlockState state = level.getBlockState(BlockPos.containing(x, ground.getAsDouble() - 0.1, z));
                if (!state.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), x, ground.getAsDouble() + 0.1, z, 3, 0.2, 0.2, 0.2, 0.15);
            }
        }
        SpellFx.sound(level, caster.position(), SoundEvents.GENERIC_EXPLODE, 1.2f, 0.5f);
        SpellFx.sound(level, caster.position(), SoundEvents.DEEPSLATE_BREAK, 2, 0.5f);
        return true;
    }
}
