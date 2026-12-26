package com.ancientarcana.block;

import com.ancientarcana.magic.Ground;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.worldgen.CryptData;
import com.ancientarcana.worldgen.CryptLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * What a sarcophagus of a crypt holds: a creature that rises once when somebody comes near, or, in that of the lich, the plan
 * of the crypt until {@link CryptData} has written it down. Those placed by players hold nothing.
 */
public final class SarcophagusBlockEntity extends BlockEntity {
    private static final int WARNING = 20, RETRY = 10;
    private static final double RANGE = 4;
    @Nullable private CryptLayout layout;
    /** Who waits inside. */
    @Nullable private EntityType<?> tenant;
    /** Ticks until it comes out, once disturbed. */
    private int rising;
    // Client
    private float lid, lidBefore;

    public SarcophagusBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.SARCOPHAGUS_ENTITY.get(), pos, state);
        lid = lidBefore = state.getValue(SarcophagusBlock.OPEN) ? 1 : 0;
    }

    public void link(CryptLayout layout) {
        this.layout = layout;
        setChanged();
        register();
    }

    private void register() {
        if (layout != null && level instanceof ServerLevel server) CryptData.get(server).register(layout);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        register();
    }

    // ------------------------------------------------------------------ ambush

    public void hide(EntityType<? extends Mob> type) {
        tenant = type;
        setChanged();
    }

    public boolean isInhabited() { return tenant != null; }

    /** @return whether somebody was inside; it happens only once */
    public boolean disturb(ServerLevel level) {
        if (tenant == null) return false;
        if (rising > 0) return true;
        rising = WARNING;
        setChanged();
        SarcophagusBlock.setOpen(level, worldPosition, true);
        SpellFx.sound(level, Vec3.atCenterOf(worldPosition), SoundEvents.SOUL_ESCAPE, 3, 0.6f);
        return true;
    }

    static void watch(Level level, BlockPos pos, BlockState state, SarcophagusBlockEntity entity) {
        if (entity.tenant == null || !(level instanceof ServerLevel server)) return;
        if (entity.rising > 0) {
            if (entity.rising % 2 == 0) server.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.03);
            entity.setChanged();
            if (--entity.rising == 0 && !entity.release(server)) entity.rising = RETRY;
        } else if (level.getGameTime() % 5 == 0 && level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, RANGE, EntitySelector.NO_CREATIVE_OR_SPECTATOR) != null) entity.disturb(server);
    }

    private boolean release(ServerLevel level) {
        if (tenant == null || !(tenant.create(level) instanceof Mob mob)) {
            tenant = null;
            return true;
        }
        Vec3 spot = Ground.free(level, mob.getType(), worldPosition, 3, true);
        if (spot == null) return false;
        tenant = null;
        mob.moveTo(spot.x, spot.y, spot.z, level.random.nextInt(360), 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(worldPosition), MobSpawnType.STRUCTURE, null, null);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        SpellFx.around(level, ParticleTypes.SCULK_SOUL, mob, 15, 0.03);
        return true;
    }

    // ------------------------------------------------------------------ lid

    static void animate(Level level, BlockPos pos, BlockState state, SarcophagusBlockEntity entity) {
        entity.lidBefore = entity.lid;
        entity.lid = Mth.approach(entity.lid, state.getValue(SarcophagusBlock.OPEN) ? 1 : 0, 1f / WARNING);
    }

    /** 0: closed, 1: open. */
    public float lid(float partialTick) { return Mth.lerp(partialTick, lidBefore, lid); }

    @Override public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(1.5); }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (layout != null) tag.put("Crypt", layout.save());
        if (tenant != null) tag.putString("Tenant", BuiltInRegistries.ENTITY_TYPE.getKey(tenant).toString());
        if (rising > 0) tag.putInt("Rising", rising);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        layout = tag.contains("Crypt") ? CryptLayout.load(tag.getCompound("Crypt")) : null;
        ResourceLocation id = tag.contains("Tenant") ? ResourceLocation.tryParse(tag.getString("Tenant")) : null;
        tenant = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        rising = tag.getInt("Rising");
    }
}
