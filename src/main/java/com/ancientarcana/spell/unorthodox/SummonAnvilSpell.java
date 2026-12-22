package com.ancientarcana.spell.unorthodox;

import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.spell.SpellContext;
import com.ancientarcana.spell.SpellMessages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Blocks;

/** Drops an ordinary anvil on a creature. It is just as dangerous to the caster. */
public final class SummonAnvilSpell extends UnorthodoxSpell {
    private static final int LOWEST = 2;

    public SummonAnvilSpell() { super(define("summon_anvil", 50, 6).param("range", 32).param("height", 10)); }

    @Override
    protected boolean cast(SpellContext ctx, LivingEntity target) {
        BlockPos head = BlockPos.containing(target.getX(), target.getY() + Math.max(0, Mth.ceil(target.getBbHeight()) - 1), target.getZ());
        int free = 0; // under a ceiling the anvil starts as high as it can
        while (free < ctx.param("height") && ctx.level().getBlockState(head.above(free + 1)).isAir() && !ctx.level().isOutsideBuildHeight(head.above(free + 1))) free++;
        if (free < LOWEST) return SpellEngine.fail(ctx.caster(), SpellMessages.noRoom());
        var state = Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, ctx.caster().getDirection().getClockWise());
        FallingBlockEntity anvil = FallingBlockEntity.fall(ctx.level(), head.above(free), state);
        anvil.setHurtsEntities(2, 40); // same as a vanilla anvil
        SpellFx.around(ctx.level(), ParticleTypes.POOF, anvil, 12, 0.03);
        SpellFx.sound(ctx.level(), anvil.position(), SoundEvents.ANVIL_PLACE, 0.6f, 1.6f);
        return true;
    }
}
