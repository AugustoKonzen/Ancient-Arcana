package com.ancientarcana.spell.unorthodox;

import com.ancientarcana.entity.PanicCreeper;
import com.ancientarcana.entity.RaisedMinion;
import com.ancientarcana.magic.Displacement;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.network.Network;
import com.ancientarcana.network.SensesPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;

/** Everything Minor Inconvenience can do. Keep it out of any text the player can read. */
public enum Inconvenience {
    FLASHBANG {
        @Override
        public boolean apply(ServerPlayer caster, LivingEntity victim) {
            ServerLevel level = caster.serverLevel();
            Vec3 eyes = victim.getEyePosition().add(victim.getLookAngle().scale(0.6));
            level.sendParticles(ParticleTypes.FLASH, eyes.x, eyes.y, eyes.z, 3, 0.1, 0.1, 0.1, 0);
            level.sendParticles(ParticleTypes.FIREWORK, eyes.x, eyes.y, eyes.z, 40, 0.1, 0.1, 0.1, 0.25);
            SpellFx.sound(level, eyes, SoundEvents.GENERIC_EXPLODE, 3, 1.8f);
            SpellFx.sound(level, eyes, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 3, 1.2f);
            SpellFx.sound(level, eyes, SoundEvents.BELL_RESONATE, 2, 2);
            if (victim instanceof ServerPlayer player) {
                Network.toPlayer(player, new SensesPacket(SensesPacket.Kind.FLASH, 110));
            } else {
                victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0, false, false), caster);
                if (victim instanceof Mob mob) mob.setTarget(null);
            }
            return true;
        }
    },
    RANDOM_TELEPORT {
        @Override
        public boolean apply(ServerPlayer caster, LivingEntity victim) {
            if (!Displacement.teleportRandomly(victim, 24, 8)) return false;
            SpellFx.around(caster.serverLevel(), ParticleTypes.PORTAL, victim, 40, 0.5);
            SpellFx.sound(caster.serverLevel(), victim.position(), SoundEvents.CHORUS_FRUIT_TELEPORT, 1, 0.8f);
            return true;
        }
    },
    BURIED {
        @Override
        public boolean apply(ServerPlayer caster, LivingEntity victim) {
            Vec3 from = victim.position();
            if (!Displacement.bury(victim, caster)) return false;
            SpellFx.sound(caster.serverLevel(), from, SoundEvents.ROOTED_DIRT_BREAK, 2, 0.6f);
            caster.serverLevel().sendParticles(ParticleTypes.POOF, from.x, from.y + 0.2, from.z, 25, 0.4, 0.1, 0.4, 0.02);
            return true;
        }
    },
    MINOR_ELEVATION {
        @Override
        public boolean apply(ServerPlayer caster, LivingEntity victim) {
            SpellFx.around(caster.serverLevel(), ParticleTypes.CLOUD, victim, 40, 0.2);
            SpellFx.sound(caster.serverLevel(), victim.position(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 3, 0.5f);
            Displacement.launch(victim, new Vec3(0, Displacement.speedToRise(1000), 0));
            return true;
        }
    },
    UPSIDE_DOWN {
        @Override
        public boolean apply(ServerPlayer caster, LivingEntity victim) {
            if (!(victim instanceof ServerPlayer player)) return false;
            Network.toPlayer(player, new SensesPacket(SensesPacket.Kind.UPSIDE_DOWN, 200));
            return true;
        }
    },
    WRONG_WAY {
        @Override
        public boolean apply(ServerPlayer caster, LivingEntity victim) {
            float yaw = victim.getYRot() + 180;
            if (victim instanceof ServerPlayer player) {
                player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, player.getXRot(), EnumSet.allOf(RelativeMovement.class));
            } else {
                victim.setYRot(yaw);
                victim.yBodyRot += 180;
                if (victim instanceof Mob mob) mob.getNavigation().stop();
            }
            victim.setYHeadRot(victim.getYHeadRot() + 180);
            return true;
        }
    },
    BUTTERFINGERS {
        @Override
        public boolean apply(ServerPlayer caster, LivingEntity victim) {
            if (victim instanceof RaisedMinion) return false; // their gear is not real
            List<Runnable> drops = new ArrayList<>();
            if (victim instanceof ServerPlayer player) {
                Inventory inventory = player.getInventory();
                for (int i = 0; i < inventory.getContainerSize(); i++) {
                    int slot = i;
                    if (!inventory.getItem(i).isEmpty()) drops.add(() -> player.drop(inventory.removeItemNoUpdate(slot), false, true));
                }
            } else {
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    ItemStack worn = victim.getItemBySlot(slot);
                    if (worn.isEmpty()) continue;
                    drops.add(() -> {
                        victim.setItemSlot(slot, ItemStack.EMPTY);
                        victim.spawnAtLocation(worn);
                    });
                }
                if (victim instanceof InventoryCarrier carrier) {
                    SimpleContainer pockets = carrier.getInventory();
                    for (int i = 0; i < pockets.getContainerSize(); i++) {
                        int slot = i;
                        if (!pockets.getItem(i).isEmpty()) drops.add(() -> victim.spawnAtLocation(pockets.removeItemNoUpdate(slot)));
                    }
                }
            }
            if (drops.isEmpty()) return false;
            drops.get(victim.getRandom().nextInt(drops.size())).run();
            SpellFx.sound(caster.serverLevel(), victim.position(), SoundEvents.ITEM_PICKUP, 1, 0.5f);
            return true;
        }
    },
    INVENTORY_MANAGEMENT {
        @Override
        public boolean apply(ServerPlayer caster, LivingEntity victim) {
            if (!(victim instanceof ServerPlayer player)) return false;
            Inventory inventory = player.getInventory();
            List<ItemStack> before = new ArrayList<>(inventory.items.subList(0, Inventory.getSelectionSize()));
            if (before.stream().allMatch(ItemStack::isEmpty)) return false;
            List<ItemStack> after = new ArrayList<>(before);
            // Rarely the order comes out the same; try again so that something is noticed.
            for (int i = 0; i < 20 && same(before, after); i++) Collections.shuffle(after, new Random(player.getRandom().nextLong()));
            for (int i = 0; i < after.size(); i++) inventory.items.set(i, after.get(i));
            inventory.setChanged();
            SpellFx.sound(caster.serverLevel(), victim.position(), SoundEvents.BUNDLE_DROP_CONTENTS, 1.5f, 0.8f);
            return true;
        }

        private static boolean same(List<ItemStack> a, List<ItemStack> b) {
            for (int i = 0; i < a.size(); i++) if (!ItemStack.matches(a.get(i), b.get(i))) return false;
            return true;
        }
    },
    CARDIAC_TEST {
        private static final int CREEPERS = 10;

        @Override
        public boolean apply(ServerPlayer caster, LivingEntity victim) {
            double radius = 1.8 + victim.getBbWidth() / 2;
            for (int i = 0; i < CREEPERS; i++) {
                double angle = Math.PI * 2 * i / CREEPERS;
                Vec3 spot = victim.position().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
                caster.serverLevel().addFreshEntity(new PanicCreeper(caster.level(), onFloor(victim, spot), victim.position(), i == 0));
            }
            return true;
        }

        /** Follows small steps in the ground; in the air or against walls the creeper stays level with the victim. */
        private static Vec3 onFloor(LivingEntity victim, Vec3 spot) {
            for (int up : new int[]{0, 1, -1, 2, -2}) {
                Vec3 there = new Vec3(spot.x, Math.floor(spot.y) + up, spot.z);
                if (Displacement.fits(victim, there) && !Displacement.fits(victim, there.add(0, -1, 0))) return there;
            }
            return spot;
        }
    };

    /** @return false when the effect makes no sense for the victim, which is then left alone */
    public abstract boolean apply(ServerPlayer caster, LivingEntity victim);
}
