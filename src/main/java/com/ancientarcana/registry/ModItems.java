package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.item.AncientGrimoireItem;
import com.ancientarcana.item.AncientSpellGloveItem;
import com.ancientarcana.item.PrimordialOfferingItem;
import com.ancientarcana.item.AncientThomeItem;
import com.ancientarcana.item.armor.ElementalArmorItem;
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
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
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
    /** Proof of victory over The Primordial. It has no use yet. */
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

    /** Items without special behaviour, in the order of the creative tab. */
    private static final List<RegistryObject<? extends Item>> TEMPLE = new ArrayList<>();

    static {
        for (Affinity a : Affinity.values()) ESSENCES.put(a, material(a.essence + "_essence", Rarity.RARE));
        ELEMENTAL_CRYSTAL = material("elemental_crystal", Rarity.EPIC);
        ELEMENTAL_FRAGMENT = material("ancient_elemental_fragment", Rarity.EPIC);
        PRIMORDIAL_CORE = ITEMS.register("primordial_core", () -> new Item(new Item.Properties().stacksTo(16).rarity(LEGENDARY).fireResistant()) {
            @Override public boolean isFoil(ItemStack stack) { return true; }
        });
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

    private static Item.Properties weapon() { return new Item.Properties().rarity(Rarity.EPIC).fireResistant(); }

    private static void block(RegistryObject<? extends Block> block) {
        TEMPLE.add(ITEMS.register(block.getId().getPath(), () -> new BlockItem(block.get(), new Item.Properties())));
    }

    private static void egg(String mob, RegistryObject<? extends EntityType<? extends Mob>> type, int background, int spots) {
        TEMPLE.add(ITEMS.register(mob + "_spawn_egg", () -> new ForgeSpawnEggItem(type, background, spots, new Item.Properties())));
    }
}
