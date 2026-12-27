package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.beyond.ReturnSigilItem;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.item.OfferingItem;
import com.ancientarcana.item.armor.ArcaneArmorItem;
import com.ancientarcana.item.weapon.ArcaneBladeItem;
import com.ancientarcana.item.weapon.GodslayerItem;
import com.ancientarcana.item.AncientGrimoireItem;
import com.ancientarcana.item.AncientSpellGloveItem;
import com.ancientarcana.item.PrimordialOfferingItem;
import com.ancientarcana.item.AncientThomeItem;
import com.ancientarcana.item.AstralBoatItem;
import com.ancientarcana.item.NecroticOfferingItem;
import com.ancientarcana.item.SacredOfferingItem;
import com.ancientarcana.item.armor.ElementalArmorItem;
import com.ancientarcana.item.armor.NecromancerArmorItem;
import com.ancientarcana.item.armor.SeraphicArmorItem;
import com.ancientarcana.item.weapon.*;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spells;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SignItem;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, AncientArcana.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AncientArcana.MOD_ID);

    public static final RegistryObject<AncientGrimoireItem> ANCIENT_GRIMOIRE = ITEMS.register("ancient_grimoire",
            () -> new AncientGrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<AncientSpellGloveItem> ANCIENT_SPELL_GLOVE = ITEMS.register("ancient_spell_glove",
            () -> new AncientSpellGloveItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<BlockItem> ANCIENT_SCRIPTORIUM = ITEMS.register("ancient_scriptorium",
            () -> new BlockItem(ModBlocks.ANCIENT_SCRIPTORIUM.get(), new Item.Properties()));

    /** One item for all unorthodox spells; the spell is in its data. For now it only exists in creative. */
    public static final RegistryObject<AncientThomeItem> ANCIENT_UNORTHODOX_THOME = ITEMS.register("ancient_unorthodox_thome",
            () -> new AncientThomeItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    // --- Elemental Temple

    public static final Rarity LEGENDARY = Rarity.create("ANCIENTARCANA_LEGENDARY", ChatFormatting.GOLD);

    public static final RegistryObject<Item> ELEMENTAL_ESSENCE = material("elemental_essence", Rarity.UNCOMMON);
    public static final Map<Affinity, RegistryObject<Item>> ESSENCES = new EnumMap<>(Affinity.class);
    public static final RegistryObject<Item> ELEMENTAL_CRYSTAL;
    public static final RegistryObject<Item> ELEMENTAL_FRAGMENT;
    /** Proof of victory over The Primordial, and one of the three hearts of the Arcane Convergence. */
    public static final RegistryObject<Item> PRIMORDIAL_CORE;

    /** Brings The Primordial back at the altar of its chamber. */
    public static final RegistryObject<PrimordialOfferingItem> PRIMORDIAL_OFFERING = ITEMS.register("primordial_offering",
            () -> new PrimordialOfferingItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant()));

    public static final RegistryObject<FlamebrandItem> FLAMEBRAND = ITEMS.register("flamebrand", () -> new FlamebrandItem(weapon()));
    public static final RegistryObject<FrostfangItem> FROSTFANG = ITEMS.register("frostfang", () -> new FrostfangItem(weapon()));
    public static final RegistryObject<GaleEdgeItem> GALE_EDGE = ITEMS.register("gale_edge", () -> new GaleEdgeItem(weapon()));
    public static final RegistryObject<EarthshatterItem> EARTHSHATTER = ITEMS.register("earthshatter", () -> new EarthshatterItem(weapon()));
    public static final RegistryObject<StormcallerItem> STORMCALLER = ITEMS.register("stormcaller", () -> new StormcallerItem(weapon()));
    public static final List<RegistryObject<? extends ElementalWeaponItem>> WEAPONS = List.of(FLAMEBRAND, FROSTFANG, GALE_EDGE, EARTHSHATTER, STORMCALLER);

    /** Elemental Armor, from head to feet. */
    public static final Map<ArmorItem.Type, RegistryObject<ElementalArmorItem>> ELEMENTAL_ARMOR = new EnumMap<>(ArmorItem.Type.class);

    // --- Ruined Sanctuary

    public static final RegistryObject<Item> RADIANT_ESSENCE = material("radiant_essence", Rarity.UNCOMMON);
    public static final RegistryObject<Item> SACRED_FEATHER = material("sacred_feather", Rarity.RARE);
    public static final RegistryObject<Item> SANCTIFIED_FRAGMENT = material("sanctified_fragment", Rarity.RARE);
    public static final RegistryObject<Item> RADIANT_CRYSTAL = material("radiant_crystal", Rarity.EPIC);
    /** Proof of victory over the Fallen Archangel, and one of the three hearts of the Arcane Convergence. */
    public static final RegistryObject<Item> RADIANT_CORE = core("radiant_core");
    public static final RegistryObject<SacredOfferingItem> SACRED_OFFERING = ITEMS.register("sacred_offering",
            () -> new SacredOfferingItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE).fireResistant()));

    public static final RegistryObject<SunbladeItem> SUNBLADE = ITEMS.register("sunblade", () -> new SunbladeItem(weapon()));
    public static final RegistryObject<AegisOfDawnItem> AEGIS_OF_DAWN = ITEMS.register("aegis_of_dawn", () -> new AegisOfDawnItem(weapon().durability(850)));
    public static final RegistryObject<JudgementItem> JUDGEMENT = ITEMS.register("judgement", () -> new JudgementItem(weapon()));
    public static final RegistryObject<DawncallerItem> DAWNCALLER = ITEMS.register("dawncaller", () -> new DawncallerItem(weapon()));
    public static final List<RegistryObject<? extends Item>> LIGHT_WEAPONS = List.of(SUNBLADE, AEGIS_OF_DAWN, JUDGEMENT, DAWNCALLER);

    /** Seraphic Armor, from head to feet. */
    public static final Map<ArmorItem.Type, RegistryObject<SeraphicArmorItem>> SERAPHIC_ARMOR = new EnumMap<>(ArmorItem.Type.class);

    // --- Forgotten Crypt

    public static final RegistryObject<Item> DARK_ESSENCE = material("dark_essence", Rarity.UNCOMMON);
    public static final RegistryObject<Item> SOUL_SHARD = material("soul_shard", Rarity.RARE);
    public static final RegistryObject<Item> CURSED_BONE = material("cursed_bone", Rarity.RARE);
    public static final RegistryObject<Item> NECROTIC_FRAGMENT = material("necrotic_fragment", Rarity.RARE);
    public static final RegistryObject<Item> SOUL_CRYSTAL = material("soul_crystal", Rarity.EPIC);
    /** Proof of victory over the Ancient Lich, and one of the three hearts of the Arcane Convergence. */
    public static final RegistryObject<Item> SOUL_CORE = core("soul_core");
    public static final RegistryObject<NecroticOfferingItem> NECROTIC_OFFERING = ITEMS.register("necrotic_offering",
            () -> new NecroticOfferingItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE).fireResistant()));

    public static final RegistryObject<SoulreaperItem> SOULREAPER = ITEMS.register("soulreaper", () -> new SoulreaperItem(weapon()));
    public static final RegistryObject<BloodletterItem> BLOODLETTER = ITEMS.register("bloodletter", () -> new BloodletterItem(weapon()));
    public static final RegistryObject<GravetideItem> GRAVETIDE = ITEMS.register("gravetide", () -> new GravetideItem(weapon()));
    public static final RegistryObject<LichStaffItem> LICH_STAFF = ITEMS.register("staff_of_the_lich", () -> new LichStaffItem(weapon()));
    public static final List<RegistryObject<? extends Item>> DARK_WEAPONS = List.of(SOULREAPER, BLOODLETTER, GRAVETIDE, LICH_STAFF);

    /** Necromancer Armor, from head to feet. */
    public static final Map<ArmorItem.Type, RegistryObject<NecromancerArmorItem>> NECROMANCER_ARMOR = new EnumMap<>(ArmorItem.Type.class);

    // --- The Arcane Beyond

    /** Spent, with the three Cores, by the Arcane Convergence. */
    public static final RegistryObject<Item> ARCANE_CATALYST = material("arcane_catalyst", Rarity.EPIC);
    public static final RegistryObject<Item> ARCANE_SHARD = material("arcane_shard", Rarity.COMMON);
    public static final RegistryObject<Item> RAW_ARCANIUM = material("raw_arcanium", Rarity.UNCOMMON);
    public static final RegistryObject<Item> ARCANIUM_INGOT = material("arcanium_ingot", Rarity.UNCOMMON);
    public static final RegistryObject<Item> RAW_AETHERIUM = material("raw_aetherium", Rarity.RARE);
    public static final RegistryObject<Item> AETHERIUM_INGOT = material("aetherium_ingot", Rarity.RARE);
    public static final RegistryObject<ReturnSigilItem> RETURN_SIGIL = ITEMS.register("return_sigil", () -> new ReturnSigilItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<AstralBoatItem> ASTRAL_BOAT = ITEMS.register("astral_boat", () -> new AstralBoatItem(false, new Item.Properties().stacksTo(1)));
    public static final RegistryObject<AstralBoatItem> ASTRAL_CHEST_BOAT = ITEMS.register("astral_chest_boat", () -> new AstralBoatItem(true, new Item.Properties().stacksTo(1)));

    // --- Arcane Citadel
    public static final RegistryObject<Item> ARCANE_ESSENCE = material("arcane_essence", Rarity.UNCOMMON);
    public static final RegistryObject<Item> CITADEL_FRAGMENT = material("citadel_fragment", Rarity.RARE);
    public static final RegistryObject<Item> RIFT_CRYSTAL = material("rift_crystal", Rarity.RARE);
    public static final RegistryObject<Item> CONVERGENT_ALLOY = material("convergent_alloy", Rarity.EPIC);
    /** Brings The First Arcanist back at the throne of its citadel. */
    public static final RegistryObject<OfferingItem> ARCANIST_OFFERING = ITEMS.register("arcanist_offering", () -> new OfferingItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    /** Proof of victory over The First Arcanist, and what every supreme piece is made around. */
    public static final RegistryObject<Item> HEART_OF_THE_FIRST_ARCANIST = shining("heart_of_the_first_arcanist", 64);
    public static final RegistryObject<Item> TRANSCENDENT_MATRIX = shining("transcendent_matrix", 64);
    public static final RegistryObject<ArcaneBladeItem> ARCANIUM_BLADE = ITEMS.register("arcanium_blade", () -> new ArcaneBladeItem(() -> ARCANIUM_INGOT.get(), "arcanium_blade", "arcane_slash", 13, 1.6f, 2900, weapon()));
    public static final RegistryObject<ArcaneBladeItem> AETHERIUM_BLADE = ITEMS.register("aetherium_blade", () -> new ArcaneBladeItem(() -> AETHERIUM_INGOT.get(), "aetherium_blade", "rift_strike", 20, 1.4f, 3800, weapon()));
    public static final RegistryObject<GodslayerItem> GODSLAYER = ITEMS.register("godslayer", () -> new GodslayerItem(new Item.Properties().rarity(LEGENDARY).fireResistant()));
    /** Arcanium, Aetherium and Transcendent Armor, each one from head to feet. */
    public static final Map<ArcaneArmorItem.Tier, Map<ArmorItem.Type, RegistryObject<ArcaneArmorItem>>> ARCANE_ARMOR = new EnumMap<>(ArcaneArmorItem.Tier.class);

    /** Items without special behaviour, in the order of the creative tab. */
    private static final List<RegistryObject<? extends Item>> TEMPLE = new ArrayList<>();

    static {
        for (Affinity a : Affinity.values()) ESSENCES.put(a, material(a.essence + "_essence", Rarity.RARE));
        ELEMENTAL_CRYSTAL = material("elemental_crystal", Rarity.EPIC);
        ELEMENTAL_FRAGMENT = material("ancient_elemental_fragment", Rarity.EPIC);
        PRIMORDIAL_CORE = core("primordial_core");
        TEMPLE.add(ELEMENTAL_ESSENCE);
        TEMPLE.addAll(ESSENCES.values());
        TEMPLE.addAll(List.of(ELEMENTAL_CRYSTAL, ELEMENTAL_FRAGMENT, PRIMORDIAL_CORE, PRIMORDIAL_OFFERING));
        TEMPLE.addAll(WEAPONS);
        for (ArmorItem.Type type : ArmorItem.Type.values()) {
            ELEMENTAL_ARMOR.put(type, ITEMS.register("elemental_" + type.getName(), () -> new ElementalArmorItem(type, new Item.Properties().rarity(Rarity.EPIC).fireResistant())));
        }
        TEMPLE.addAll(ELEMENTAL_ARMOR.values());
        for (var block : List.of(ModBlocks.ARCANE_STONE, ModBlocks.ARCANE_BRICKS, ModBlocks.CRACKED_ARCANE_BRICKS, ModBlocks.ARCANE_TILES, ModBlocks.PRIMORDIAL_STONE, ModBlocks.ELEMENTAL_BRAZIER)) block(block);
        ModBlocks.RUNES.values().forEach(ModItems::block);
        ModBlocks.SEALS.values().forEach(ModItems::block);
        for (Affinity a : Affinity.values()) egg(a.wisp + "_wisp", ModEntities.WISPS.get(a), a.color, 0xFFFFFF);
        egg("ancient_elemental_guardian", ModEntities.GUARDIAN, 0x3C3A4C, 0x7FD8FF);
        egg("elemental_golem", ModEntities.GOLEM, 0x4A4650, 0x8FC05A);
        egg("the_primordial", ModEntities.PRIMORDIAL, 0x201C2A, 0xFFD24A);

        TEMPLE.addAll(List.of(RADIANT_ESSENCE, SACRED_FEATHER, SANCTIFIED_FRAGMENT, RADIANT_CRYSTAL, RADIANT_CORE, SACRED_OFFERING));
        TEMPLE.addAll(LIGHT_WEAPONS);
        for (ArmorItem.Type type : ArmorItem.Type.values()) {
            SERAPHIC_ARMOR.put(type, ITEMS.register("seraphic_" + type.getName(), () -> new SeraphicArmorItem(type, new Item.Properties().rarity(Rarity.EPIC).fireResistant())));
        }
        TEMPLE.addAll(SERAPHIC_ARMOR.values());
        for (var block : List.of(ModBlocks.SANCTIFIED_STONE, ModBlocks.SANCTIFIED_BRICKS, ModBlocks.CRACKED_SANCTIFIED_BRICKS, ModBlocks.RADIANT_RUNE, ModBlocks.SACRED_BRAZIER,
                ModBlocks.BELL_OF_DAWN, ModBlocks.SANCTUM_GATE, ModBlocks.RADIANT_ALTAR)) block(block);
        egg("radiant_spirit", ModEntities.RADIANT_SPIRIT, 0xFFFDF0, 0xFFD75E);
        egg("fallen_guardian", ModEntities.FALLEN_GUARDIAN, 0xD9D6CC, 0xB88A2A);
        egg("cathedral_sentinel", ModEntities.CATHEDRAL_SENTINEL, 0xA9A79F, 0xFFE9A8);
        egg("lost_acolyte", ModEntities.LOST_ACOLYTE, 0x8C7B5E, 0xF0E6C8);
        egg("fallen_archangel", ModEntities.FALLEN_ARCHANGEL, 0xFFFFFF, 0xE0A11C);

        TEMPLE.addAll(List.of(DARK_ESSENCE, SOUL_SHARD, CURSED_BONE, NECROTIC_FRAGMENT, SOUL_CRYSTAL, SOUL_CORE, NECROTIC_OFFERING));
        TEMPLE.addAll(DARK_WEAPONS);
        for (ArmorItem.Type type : ArmorItem.Type.values()) {
            NECROMANCER_ARMOR.put(type, ITEMS.register("necromancer_" + type.getName(), () -> new NecromancerArmorItem(type, new Item.Properties().rarity(Rarity.EPIC).fireResistant())));
        }
        TEMPLE.addAll(NECROMANCER_ARMOR.values());
        for (var block : List.of(ModBlocks.NECROTIC_STONE, ModBlocks.NECROTIC_BRICKS, ModBlocks.CRACKED_NECROTIC_BRICKS, ModBlocks.SOUL_RUNE, ModBlocks.SOUL_BRAZIER,
                ModBlocks.FUNERARY_SARCOPHAGUS, ModBlocks.ANCIENT_SARCOPHAGUS)) block(block);
        egg("restless_soul", ModEntities.RESTLESS_SOUL, 0x9FB8FF, 0x5A3F9E);
        egg("crypt_knight", ModEntities.CRYPT_KNIGHT, 0x2E2A38, 0xD8D0B8);
        egg("grave_stalker", ModEntities.GRAVE_STALKER, 0x17141F, 0x8E4BD8);
        egg("bone_colossus", ModEntities.BONE_COLOSSUS, 0xD8D0B8, 0x4B4458);
        egg("ancient_lich", ModEntities.ANCIENT_LICH, 0x1C1228, 0xC79BFF);

        TEMPLE.addAll(List.of(ARCANE_CATALYST, ARCANE_SHARD, RAW_ARCANIUM, ARCANIUM_INGOT, RAW_AETHERIUM, AETHERIUM_INGOT, RETURN_SIGIL));
        BeyondBlocks.WITH_ITEM.forEach(ModItems::block);
        TEMPLE.add(ITEMS.register("astral_door", () -> new DoubleHighBlockItem(BeyondBlocks.ASTRAL_DOOR.get(), new Item.Properties())));
        TEMPLE.add(ITEMS.register("astral_sign", () -> new SignItem(new Item.Properties().stacksTo(16), BeyondBlocks.ASTRAL_SIGN.get(), BeyondBlocks.ASTRAL_WALL_SIGN.get())));
        TEMPLE.add(ITEMS.register("astral_hanging_sign", () -> new HangingSignItem(BeyondBlocks.ASTRAL_HANGING_SIGN.get(), BeyondBlocks.ASTRAL_WALL_HANGING_SIGN.get(), new Item.Properties().stacksTo(16))));
        TEMPLE.addAll(List.of(ASTRAL_BOAT, ASTRAL_CHEST_BOAT));

        TEMPLE.addAll(List.of(ARCANE_ESSENCE, CITADEL_FRAGMENT, RIFT_CRYSTAL, CONVERGENT_ALLOY, ARCANIST_OFFERING, HEART_OF_THE_FIRST_ARCANIST, TRANSCENDENT_MATRIX, ARCANIUM_BLADE, AETHERIUM_BLADE, GODSLAYER));
        for (ArcaneArmorItem.Tier tier : ArcaneArmorItem.Tier.values()) {
            Map<ArmorItem.Type, RegistryObject<ArcaneArmorItem>> set = new EnumMap<>(ArmorItem.Type.class);
            for (ArmorItem.Type type : ArmorItem.Type.values()) {
                set.put(type, ITEMS.register(tier.id() + "_" + type.getName(), () -> new ArcaneArmorItem(tier, type, new Item.Properties().rarity(tier == ArcaneArmorItem.Tier.TRANSCENDENT ? LEGENDARY : Rarity.EPIC).fireResistant())));
            }
            ARCANE_ARMOR.put(tier, set);
            TEMPLE.addAll(set.values());
        }
        CitadelBlocks.WITH_ITEM.forEach(ModItems::block);
        egg("rift_wraith", ModEntities.RIFT_WRAITH, 0x1B1240, 0xB77BFF);
        egg("astral_sentinel", ModEntities.ASTRAL_SENTINEL, 0x2B3658, 0x8FD0FF);
        egg("convergence_mage", ModEntities.CONVERGENCE_MAGE, 0x2A1F3D, 0xF2C65A);
        egg("arcane_colossus", ModEntities.ARCANE_COLOSSUS, 0x39435F, 0x7FE0FF);
        egg("the_first_arcanist", ModEntities.FIRST_ARCANIST, 0x0B0A12, 0xE6F4FF);
    }

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.ancientarcana"))
            .icon(() -> ANCIENT_GRIMOIRE.get().getDefaultInstance())
            .displayItems((params, output) -> {
                output.accept(ANCIENT_GRIMOIRE.get());
                output.accept(ANCIENT_SCRIPTORIUM.get());
                output.accept(ANCIENT_SPELL_GLOVE.get());
                Spells.ofSchool(School.UNORTHODOX).forEach(spell -> output.accept(AncientThomeItem.of(spell)));
                TEMPLE.forEach(item -> output.accept(item.get()));
                ModEnchantments.ENCHANTMENTS.getEntries().forEach(e -> output.accept(
                        EnchantedBookItem.createForEnchantment(new EnchantmentInstance(e.get(), e.get().getMaxLevel()))));
            }).build());

    private ModItems() {}

    private static RegistryObject<Item> material(String name, Rarity rarity) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().rarity(rarity)));
    }

    /** Shines like something enchanted. */
    private static RegistryObject<Item> core(String name) { return shining(name, 16); }

    private static RegistryObject<Item> shining(String name, int stack) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().stacksTo(stack).rarity(LEGENDARY).fireResistant()) {
            @Override public boolean isFoil(ItemStack stack) { return true; }
        });
    }

    private static Item.Properties weapon() { return new Item.Properties().rarity(Rarity.EPIC).fireResistant(); }

    private static void block(RegistryObject<? extends Block> block) {
        TEMPLE.add(ITEMS.register(block.getId().getPath(), () -> new BlockItem(block.get(), new Item.Properties())));
    }

    private static void egg(String mob, RegistryObject<? extends EntityType<? extends Mob>> type, int background, int spots) {
        TEMPLE.add(ITEMS.register(mob + "_spawn_egg", () -> new ForgeSpawnEggItem(type, background, spots, new Item.Properties())));
    }
}
