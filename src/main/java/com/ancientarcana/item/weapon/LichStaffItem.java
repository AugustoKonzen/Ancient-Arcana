package com.ancientarcana.item.weapon;

import com.ancientarcana.config.AAConfig;
import com.ancientarcana.entity.SpectralWarrior;
import com.ancientarcana.magic.Ground;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Staff of the necromancers. Spells of Darkness can be cast with it, as with the glove; see CastingFocus and SpellContext. */
public final class LichStaffItem extends DarkWeaponItem {
    private static final double DISTANCE = 2.2;

    public LichStaffItem(Properties properties) { super("grave_legion", 5, 1.2f, 1800, false, properties); }

    @Override public String keyHint() { return "key.staff"; }
    @Override public Object[] abilityArgs() {
        return new Object[]{AAConfig.weapon("grave_legion_count"), AAConfig.weapon("grave_legion_seconds"), AAConfig.weapon("grave_legion_health"), AAConfig.weapon("grave_legion_damage")};
    }
    @Override public Object[] passiveArgs() { return new Object[]{ActiveAbility.percent("lich_staff_darkness_power")}; }

    @Override
    public Component obstacle(ServerPlayer player, ItemStack stack) {
        for (ServerLevel level : player.server.getAllLevels()) {
            if (!level.getEntities(ModEntities.SPECTRAL_WARRIOR.get(), e -> e.isAlive() && player.getUUID().equals(e.getOwnerUUID())).isEmpty()) return Component.translatable("message.ancientarcana.legion_active");
        }
        return null;
    }

    @Override
    public void activate(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        int count = (int) AAConfig.weaponValue("grave_legion_count"), lifetime = (int) (AAConfig.weaponValue("grave_legion_seconds") * 20);
        for (int i = 0; i < count; i++) {
            Vec3 spot = spot(player, level, player.getYRot() + 360f * i / count);
            SpectralWarrior warrior = new SpectralWarrior(ModEntities.SPECTRAL_WARRIOR.get(), level);
            warrior.moveTo(spot.x, spot.y, spot.z, player.getYRot(), 0);
            warrior.bind(player, lifetime, (float) AAConfig.weaponValue("grave_legion_damage"), (float) AAConfig.weaponValue("grave_legion_health"));
            level.addFreshEntity(warrior);
            SpellFx.around(level, ParticleTypes.SCULK_SOUL, warrior, 15, 0.03);
        }
        SpellFx.ring(level, ParticleTypes.SOUL_FIRE_FLAME, player.position().add(0, 0.2, 0), DISTANCE, 40);
        SpellFx.sound(level, player.position(), SoundEvents.EVOKER_PREPARE_SUMMON, 1.5f, 0.6f);
    }

    /** Beside the player, or where the player stands if there is no room. */
    private static Vec3 spot(ServerPlayer player, ServerLevel level, float yaw) {
        for (double r = DISTANCE; r >= 0.8; r -= 0.7) {
            Vec3 at = player.position().add(Vec3.directionFromRotation(0, yaw).scale(r));
            var ground = Ground.find(level, at.x, at.y, at.z, 3);
            if (ground.isPresent() && level.noCollision(ModEntities.SPECTRAL_WARRIOR.get().getAABB(at.x, ground.getAsDouble() + 0.05, at.z))) return new Vec3(at.x, ground.getAsDouble(), at.z);
        }
        return player.position();
    }
}
