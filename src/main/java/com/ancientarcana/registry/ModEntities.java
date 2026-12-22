package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = AncientArcana.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, AncientArcana.MOD_ID);

    public static final RegistryObject<EntityType<FireballProjectile>> FIREBALL = projectile("fireball", FireballProjectile::new);
    public static final RegistryObject<EntityType<FrostboltProjectile>> FROSTBOLT = projectile("frostbolt", FrostboltProjectile::new);
    public static final RegistryObject<EntityType<SpellVisual>> SPELL_VISUAL = ENTITIES.register("spell_visual",
            () -> EntityType.Builder.<SpellVisual>of(SpellVisual::new, MobCategory.MISC).sized(1, 1).noSave().noSummon().fireImmune()
                    .clientTrackingRange(6).updateInterval(1).build("spell_visual"));
    public static final RegistryObject<EntityType<RaisedSkeleton>> RAISED_SKELETON = ENTITIES.register("raised_skeleton",
            () -> EntityType.Builder.<RaisedSkeleton>of(RaisedSkeleton::new, MobCategory.MISC).sized(0.6f, 1.99f).clientTrackingRange(8).build("raised_skeleton"));
    public static final RegistryObject<EntityType<RaisedZombie>> RAISED_ZOMBIE = ENTITIES.register("raised_zombie",
            () -> EntityType.Builder.<RaisedZombie>of(RaisedZombie::new, MobCategory.MISC).sized(0.6f, 1.95f).clientTrackingRange(8).build("raised_zombie"));

    private ModEntities() {}

    private static <T extends Entity> RegistryObject<EntityType<T>> projectile(String name, EntityType.EntityFactory<T> factory) {
        return ENTITIES.register(name, () -> EntityType.Builder.of(factory, MobCategory.MISC).sized(0.4f, 0.4f).noSave()
                .clientTrackingRange(6).updateInterval(2).build(name));
    }

    @SubscribeEvent
    public static void createAttributes(EntityAttributeCreationEvent event) {
        event.put(RAISED_SKELETON.get(), AbstractSkeleton.createAttributes().build());
        event.put(RAISED_ZOMBIE.get(), Zombie.createAttributes().build());
    }
}
