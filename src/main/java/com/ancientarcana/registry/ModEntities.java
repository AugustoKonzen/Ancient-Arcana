package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.entity.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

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

    public static final RegistryObject<EntityType<FishProjectile>> FISH = projectile("fish", FishProjectile::new);
    public static final RegistryObject<EntityType<PanicCreeper>> PANIC_CREEPER = ENTITIES.register("panic_creeper",
            () -> EntityType.Builder.<PanicCreeper>of(PanicCreeper::new, MobCategory.MISC).sized(0.6f, 1.7f).noSave().noSummon().clientTrackingRange(8).build("panic_creeper"));

    // --- Elemental Temple

    public static final RegistryObject<EntityType<ElementalBolt>> ELEMENTAL_BOLT = projectile("elemental_bolt", ElementalBolt::new);
    public static final Map<Affinity, RegistryObject<EntityType<ElementalWisp>>> WISPS = new EnumMap<>(Affinity.class);
    public static final RegistryObject<EntityType<AncientElementalGuardian>> GUARDIAN = monster("ancient_elemental_guardian", AncientElementalGuardian::new, 0.8f, 2.15f);
    public static final RegistryObject<EntityType<ElementalGolem>> GOLEM = monster("elemental_golem", ElementalGolem::new, 1.5f, 2.7f);
    public static final RegistryObject<EntityType<ThePrimordial>> PRIMORDIAL = monster("the_primordial", ThePrimordial::new, 2.3f, 4.2f);

    // --- Ruined Sanctuary

    public static final RegistryObject<EntityType<LightBolt>> LIGHT_BOLT = projectile("light_bolt", LightBolt::new);
    public static final RegistryObject<EntityType<RadiantSpirit>> RADIANT_SPIRIT = monster("radiant_spirit", RadiantSpirit::new, 0.6f, 0.8f);
    public static final RegistryObject<EntityType<FallenGuardian>> FALLEN_GUARDIAN = monster("fallen_guardian", FallenGuardian::new, 0.7f, 2);
    public static final RegistryObject<EntityType<CathedralSentinel>> CATHEDRAL_SENTINEL = monster("cathedral_sentinel", CathedralSentinel::new, 1.2f, 2.7f);
    public static final RegistryObject<EntityType<LostAcolyte>> LOST_ACOLYTE = monster("lost_acolyte", LostAcolyte::new, 0.6f, 1.95f);
    public static final RegistryObject<EntityType<FallenArchangel>> FALLEN_ARCHANGEL = monster("fallen_archangel", FallenArchangel::new, 1.1f, 3.1f);

    // --- Forgotten Crypt

    public static final RegistryObject<EntityType<DarkBolt>> DARK_BOLT = projectile("dark_bolt", DarkBolt::new);
    public static final RegistryObject<EntityType<RestlessSoul>> RESTLESS_SOUL = monster("restless_soul", RestlessSoul::new, 0.6f, 1.5f);
    public static final RegistryObject<EntityType<CryptKnight>> CRYPT_KNIGHT = monster("crypt_knight", CryptKnight::new, 0.7f, 2);
    public static final RegistryObject<EntityType<GraveStalker>> GRAVE_STALKER = monster("grave_stalker", GraveStalker::new, 0.6f, 1.8f);
    public static final RegistryObject<EntityType<BoneColossus>> BONE_COLOSSUS = monster("bone_colossus", BoneColossus::new, 1.4f, 2.9f);
    public static final RegistryObject<EntityType<AncientLich>> ANCIENT_LICH = monster("ancient_lich", AncientLich::new, 0.9f, 2.9f);
    public static final RegistryObject<EntityType<SpectralWarrior>> SPECTRAL_WARRIOR = ENTITIES.register("spectral_warrior",
            () -> EntityType.Builder.<SpectralWarrior>of(SpectralWarrior::new, MobCategory.MISC).sized(0.6f, 1.95f).clientTrackingRange(8).build("spectral_warrior"));

    static {
        for (Affinity a : Affinity.values()) {
            WISPS.put(a, ENTITIES.register(a.wisp + "_wisp", () -> {
                var builder = EntityType.Builder.<ElementalWisp>of((type, level) -> new ElementalWisp(type, level, a), MobCategory.MONSTER).sized(0.6f, 0.7f).clientTrackingRange(8);
                return (a == Affinity.FIRE ? builder.fireImmune() : builder).build(a.wisp + "_wisp");
            }));
        }
    }

    // --- The Arcane Beyond

    public static final RegistryObject<EntityType<AstralBoat>> ASTRAL_BOAT = ENTITIES.register("astral_boat",
            () -> EntityType.Builder.<AstralBoat>of(AstralBoat::new, MobCategory.MISC).sized(1.375f, 0.5625f).clientTrackingRange(10).build("astral_boat"));
    public static final RegistryObject<EntityType<AstralBoat.WithChest>> ASTRAL_CHEST_BOAT = ENTITIES.register("astral_chest_boat",
            () -> EntityType.Builder.<AstralBoat.WithChest>of(AstralBoat.WithChest::new, MobCategory.MISC).sized(1.375f, 0.5625f).clientTrackingRange(10).build("astral_chest_boat"));

    // --- Arcane Citadel
    public static final RegistryObject<EntityType<ArcaneBolt>> ARCANE_BOLT = projectile("arcane_bolt", ArcaneBolt::new);
    public static final RegistryObject<EntityType<AnnihilationWave>> ANNIHILATION_WAVE = ENTITIES.register("annihilation_wave",
            () -> EntityType.Builder.<AnnihilationWave>of(AnnihilationWave::new, MobCategory.MISC).sized(1, 1).noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(1).build("annihilation_wave"));
    public static final RegistryObject<EntityType<RiftWraith>> RIFT_WRAITH = monster("rift_wraith", RiftWraith::new, 0.7f, 2);
    public static final RegistryObject<EntityType<AstralSentinel>> ASTRAL_SENTINEL = monster("astral_sentinel", AstralSentinel::new, 0.9f, 2.7f);
    public static final RegistryObject<EntityType<ConvergenceMage>> CONVERGENCE_MAGE = monster("convergence_mage", ConvergenceMage::new, 0.65f, 2);
    public static final RegistryObject<EntityType<ArcaneColossus>> ARCANE_COLOSSUS = monster("arcane_colossus", ArcaneColossus::new, 1.8f, 3.6f);
    /** Servants of The First Arcanist, for a while. */
    public static final RegistryObject<EntityType<ArcaneEcho>> ARCANE_ECHO = ENTITIES.register("arcane_echo",
            () -> EntityType.Builder.<ArcaneEcho>of(ArcaneEcho::new, MobCategory.MISC).sized(0.7f, 2).clientTrackingRange(8).build("arcane_echo"));
    public static final RegistryObject<EntityType<FirstArcanist>> FIRST_ARCANIST = monster("the_first_arcanist", FirstArcanist::new, 0.95f, 3);

    private ModEntities() {}

    private static <T extends Mob> RegistryObject<EntityType<T>> monster(String name, EntityType.EntityFactory<T> factory, float width, float height) {
        return ENTITIES.register(name, () -> EntityType.Builder.of(factory, MobCategory.MONSTER).sized(width, height).clientTrackingRange(10).build(name));
    }

    private static <T extends Entity> RegistryObject<EntityType<T>> projectile(String name, EntityType.EntityFactory<T> factory) {
        return ENTITIES.register(name, () -> EntityType.Builder.of(factory, MobCategory.MISC).sized(0.4f, 0.4f).noSave()
                .clientTrackingRange(6).updateInterval(2).build(name));
    }

    /** The others are only found where the citadel put them. */
    @SubscribeEvent
    public static void placements(SpawnPlacementRegisterEvent event) {
        event.register(RIFT_WRAITH.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, RiftWraith::canAppear, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    @SubscribeEvent
    public static void createAttributes(EntityAttributeCreationEvent event) {
        event.put(RAISED_SKELETON.get(), AbstractSkeleton.createAttributes().build());
        event.put(RAISED_ZOMBIE.get(), Zombie.createAttributes().build());
        event.put(PANIC_CREEPER.get(), Creeper.createAttributes().build());
        WISPS.forEach((affinity, type) -> event.put(type.get(), ElementalWisp.createAttributes(affinity).build()));
        event.put(GUARDIAN.get(), AncientElementalGuardian.createAttributes().build());
        event.put(GOLEM.get(), ElementalGolem.createAttributes().build());
        event.put(PRIMORDIAL.get(), ThePrimordial.createAttributes().build());
        event.put(RADIANT_SPIRIT.get(), RadiantSpirit.createAttributes().build());
        event.put(FALLEN_GUARDIAN.get(), FallenGuardian.createAttributes().build());
        event.put(CATHEDRAL_SENTINEL.get(), CathedralSentinel.createAttributes().build());
        event.put(LOST_ACOLYTE.get(), LostAcolyte.createAttributes().build());
        event.put(FALLEN_ARCHANGEL.get(), FallenArchangel.createAttributes().build());
        event.put(RESTLESS_SOUL.get(), RestlessSoul.createAttributes().build());
        event.put(CRYPT_KNIGHT.get(), CryptKnight.createAttributes().build());
        event.put(GRAVE_STALKER.get(), GraveStalker.createAttributes().build());
        event.put(BONE_COLOSSUS.get(), BoneColossus.createAttributes().build());
        event.put(ANCIENT_LICH.get(), AncientLich.createAttributes().build());
        event.put(SPECTRAL_WARRIOR.get(), SpectralWarrior.createAttributes().build());
        event.put(RIFT_WRAITH.get(), RiftWraith.createAttributes().build());
        event.put(ASTRAL_SENTINEL.get(), AstralSentinel.createAttributes().build());
        event.put(CONVERGENCE_MAGE.get(), ConvergenceMage.createAttributes().build());
        event.put(ARCANE_COLOSSUS.get(), ArcaneColossus.createAttributes().build());
        event.put(ARCANE_ECHO.get(), ArcaneEcho.createAttributes().build());
        event.put(FIRST_ARCANIST.get(), FirstArcanist.createAttributes().build());
    }
}
