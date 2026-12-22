package com.ancientarcana.spell.elemental;

import com.ancientarcana.entity.FrostboltProjectile;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Items;

/** Ice projectile whose Slowness grows with consecutive hits. */
public final class FrostboltSpell extends Spell {
    public FrostboltSpell() {
        super(define("frostbolt", School.ELEMENTAL, Element.ICE).mana(200, 25).cooldown(2).tree(2, 0)
                .item(Items.SNOWBALL, 16).item(Items.ICE, 8).item(Items.PACKED_ICE, 4)
                .param("damage", 6).param("range", 40).param("slow_seconds", 5).param("max_slow_level", 4).param("projectile_speed", 1.8));
    }

    @Override
    public boolean cast(SpellContext ctx) {
        FrostboltProjectile bolt = new FrostboltProjectile(ctx.level(), ctx.caster());
        bolt.configure(ctx.powered("damage"), ctx.ticks("slow_seconds"), (int) ctx.param("max_slow_level"));
        bolt.launch(ctx.look(), ctx.param("projectile_speed"), ctx.ranged("range"));
        ctx.level().addFreshEntity(bolt);
        SpellFx.sound(ctx.level(), ctx.eye(), SoundEvents.GLASS_BREAK, 0.5f, 1.6f);
        return true;
    }
}
