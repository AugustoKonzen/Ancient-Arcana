package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.item.AncientGrimoireItem;
import com.ancientarcana.item.AncientSpellGloveItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, AncientArcana.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AncientArcana.MOD_ID);

    public static final RegistryObject<AncientGrimoireItem> ANCIENT_GRIMOIRE = ITEMS.register("ancient_grimoire",
            () -> new AncientGrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<AncientSpellGloveItem> ANCIENT_SPELL_GLOVE = ITEMS.register("ancient_spell_glove",
            () -> new AncientSpellGloveItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<BlockItem> ANCIENT_SCRIPTORIUM = ITEMS.register("ancient_scriptorium",
            () -> new BlockItem(ModBlocks.ANCIENT_SCRIPTORIUM.get(), new Item.Properties()));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.ancientarcana"))
            .icon(() -> ANCIENT_GRIMOIRE.get().getDefaultInstance())
            .displayItems((params, output) -> {
                output.accept(ANCIENT_GRIMOIRE.get());
                output.accept(ANCIENT_SCRIPTORIUM.get());
                output.accept(ANCIENT_SPELL_GLOVE.get());
                ModEnchantments.ENCHANTMENTS.getEntries().forEach(e -> output.accept(
                        EnchantedBookItem.createForEnchantment(new EnchantmentInstance(e.get(), e.get().getMaxLevel()))));
            }).build());

    private ModItems() {}
}
