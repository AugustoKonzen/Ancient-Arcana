package com.ancientarcana.spell.unorthodox;

import com.ancientarcana.entity.FishProjectile;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.sounds.SoundEvents;

/** Fish. */
public final class FishSpell extends UnorthodoxSpell {
    public FishSpell() {
        super(define("fish", 25, 2).param("damage", 0.5).param("knockback", 2.2).param("range", 40).param("projectile_speed", 1.6));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        FishProjectile fish = new FishProjectile(ctx.level(), ctx.caster(), ctx.powered("damage"), ctx.powered("knockback"));
        fish.launch(ctx.look(), ctx.param("projectile_speed"), ctx.ranged("range"));
        ctx.level().addFreshEntity(fish);
        SpellFx.sound(ctx.level(), ctx.eye(), SoundEvents.PUFFER_FISH_FLOP, 1.5f, 0.8f);
        SpellFx.sound(ctx.level(), ctx.eye(), SoundEvents.FISHING_BOBBER_THROW, 1, 0.6f);
        return true;
    }
}
