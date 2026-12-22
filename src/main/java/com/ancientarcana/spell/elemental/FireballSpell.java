package com.ancientarcana.spell.elemental;

import com.ancientarcana.entity.FireballProjectile;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Items;

/** Fire projectile with a small explosion that never breaks blocks. */
public final class FireballSpell extends Spell {
    public FireballSpell() {
        super(define("fireball", School.ELEMENTAL, Element.FIRE).mana(150, 25).cooldown(2).tree(1, 0)
                .item(Items.BLAZE_POWDER, 8).item(Items.COAL, 4).item(Items.FIRE_CHARGE, 1)
                .param("damage", 7).param("range", 40).param("explosion_radius", 2.5).param("burn_seconds", 5).param("projectile_speed", 1.4));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        FireballProjectile ball = new FireballProjectile(ctx.level(), ctx.caster());
        ball.configure(ctx.powered("damage"), ctx.param("explosion_radius"), (int) ctx.param("burn_seconds"));
        ball.launch(ctx.look(), ctx.param("projectile_speed"), ctx.ranged("range"));
        ctx.level().addFreshEntity(ball);
        SpellFx.sound(ctx.level(), ctx.eye(), SoundEvents.BLAZE_SHOOT, 0.8f, 1.1f);
        return true;
    }
}
