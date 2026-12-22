package com.ancientarcana.spell.elemental;

import com.ancientarcana.entity.SpellVisual;
import com.ancientarcana.magic.Ground;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.magic.SpellScheduler;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import com.ancientarcana.spell.SpellMessages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;

/** Spikes erupt one after another along the ground. They are visuals only, so the terrain is never modified. */
public final class StoneSpikeSpell extends Spell {
    public StoneSpikeSpell() {
        super(define("stone_spike", School.ELEMENTAL, Element.EARTH).mana(450, 75).cooldown(6).tree(3, 0)
                .item(Items.STONE, 32).item(Items.POINTED_DRIPSTONE, 16).item(Items.IRON_INGOT, 8).item(Items.OBSIDIAN, 4)
                .param("damage", 12).param("range", 12).param("launch_strength", 0.75).param("ticks_between_spikes", 2).param("spike_seconds", 1.5));
    }

    @Override
    public int completionDelay(SpellContext ctx) {
        return (int) (ctx.ranged("range") * ctx.param("ticks_between_spikes"));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        ServerPlayer caster = ctx.caster();
        ServerLevel level = ctx.level();
        // Yaw only, so looking at the sky or the floor still gives a valid direction.
        Vec3 direction = Vec3.directionFromRotation(0, caster.getYRot());
        List<Vec3> positions = new ArrayList<>();
        double y = caster.getY();
        int length = (int) ctx.ranged("range");
        for (int i = 1; i <= length; i++) {
            Vec3 p = caster.position().add(direction.scale(i + 0.5));
            OptionalDouble ground = Ground.find(level, p.x, y, p.z, 3);
            if (ground.isEmpty()) break;
            y = ground.getAsDouble();
            positions.add(new Vec3(p.x, y, p.z));
        }
        if (positions.isEmpty()) return SpellEngine.fail(caster, SpellMessages.noGround());

        float damage = ctx.powered("damage");
        double launch = ctx.param("launch_strength");
        int lifetime = ctx.ticks("spike_seconds");
        int interval = (int) ctx.param("ticks_between_spikes");
        Set<UUID> hit = new HashSet<>();
        for (int i = 0; i < positions.size(); i++) {
            Vec3 pos = positions.get(i);
            SpellScheduler.schedule(i * interval, () -> erupt(level, caster, pos, damage, launch, lifetime, hit));
        }
        return true;
    }

    private void erupt(ServerLevel level, ServerPlayer caster, Vec3 pos, float damage, double launch, int lifetime, Set<UUID> hit) {
        level.addFreshEntity(SpellVisual.spike(level, pos, lifetime));
        BlockState ground = level.getBlockState(BlockPos.containing(pos.x, pos.y - 0.1, pos.z));
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), pos.x, pos.y + 0.1, pos.z, 15, 0.4, 0.1, 0.4, 0.1);
        }
        SpellFx.sound(level, pos, SoundEvents.DRIPSTONE_BLOCK_BREAK, 1, 0.6f);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(0.8, 0, 0.8).expandTowards(0, 2.2, 0),
                e -> Targeting.canHarm(caster, e))) {
            if (!hit.add(target.getUUID())) continue;
            Targeting.hurt(caster, element(), target, damage);
            Targeting.push(target, new Vec3(0, launch, 0));
        }
    }
}
