package com.ancientarcana.entity;

import com.ancientarcana.worldgen.CryptData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;

import javax.annotation.Nullable;
import java.util.UUID;

/** Bond of a spectral creature with the lich that called it. It ends at a given moment, seen or not, or when the lich falls. */
final class Servitude {
    static final double HEALTH = 0.6, DAMAGE = 0.7;
    @Nullable private UUID lich;
    private long until;

    boolean isBound() { return lich != null; }
    double power() { return isBound() ? DAMAGE : 1; }

    void bind(Mob servant, AncientLich lich) {
        this.lich = lich.getUUID();
        until = servant.level().getGameTime() + AncientLich.SERVANT_TICKS;
        scale(servant.getAttribute(Attributes.MAX_HEALTH), HEALTH);
        scale(servant.getAttribute(Attributes.ATTACK_DAMAGE), DAMAGE);
        servant.setHealth(servant.getMaxHealth());
        servant.setPersistenceRequired();
        servant.setCanPickUpLoot(false);
    }

    private static void scale(@Nullable AttributeInstance attribute, double by) { if (attribute != null) attribute.setBaseValue(attribute.getBaseValue() * by); }

    void tick(Mob servant) {
        if (lich == null || !(servant.level() instanceof ServerLevel level) || !servant.isAlive()) return;
        if (level.getGameTime() < until && !CryptData.get(level).isFallen(lich)) return;
        level.sendParticles(ParticleTypes.SOUL, servant.getX(), servant.getY(0.5), servant.getZ(), 15, 0.3, 0.5, 0.3, 0.03);
        servant.discard();
    }

    void save(CompoundTag tag) {
        if (lich == null) return;
        tag.putUUID("Lich", lich);
        tag.putLong("Until", until);
    }

    void load(CompoundTag tag) {
        lich = tag.hasUUID("Lich") ? tag.getUUID("Lich") : null;
        until = tag.getLong("Until");
    }
}
