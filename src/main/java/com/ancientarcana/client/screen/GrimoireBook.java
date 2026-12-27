package com.ancientarcana.client.screen;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.beyond.ConvergenceStructure;
import com.ancientarcana.client.ClientSetup;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.item.armor.ArcaneArmorItem;
import com.ancientarcana.item.armor.AttunedArmorItem;
import com.ancientarcana.item.armor.ElementalArmorItem;
import com.ancientarcana.item.weapon.ActiveAbility;
import com.ancientarcana.item.weapon.ElementalWeaponItem;
import com.ancientarcana.item.weapon.GodslayerItem;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.registry.BeyondBlocks;
import com.ancientarcana.registry.CitadelBlocks;
import com.ancientarcana.registry.ModBlocks;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.Spells;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.registries.RegistryObject;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;
import javax.annotation.Nullable;

/**
 * Contents of the grimoire: categories, their entries and what each entry says, without any layout. Numbers, spells
 * and requirements come from the live definitions and the synchronised config, so the text cannot disagree with the rules.
 */
final class GrimoireBook {
    static final String INDEX = "index";

    /** Something drawn as 16x16: an item or a spell. */
    record Icon(ItemStack stack, @Nullable Spell spell) {
        static Icon of(ItemLike item) { return new Icon(new ItemStack(item), null); }
        static Icon of(Spell spell) { return new Icon(ItemStack.EMPTY, spell); }
    }

    /** Pieces of an entry, in reading order. */
    sealed interface Part {}
    record Text(Component text) implements Part {}
    /** A short text, without space after it. */
    record Stat(Component text) implements Part {}
    /** A line in the middle of the page. */
    record Centered(Component text) implements Part {}
    record Heading(Component text) implements Part {}
    /** A line that opens another entry. */
    record Link(Component text, String entry) implements Part {}
    record ItemRow(List<ItemStack> stacks) implements Part {}
    record Recipe(ResourceLocation id) implements Part {}
    record Portrait(Spell spell) implements Part {}
    record PageBreak() implements Part {}
    /** One layer of the Arcane Convergence seen from above. */
    record Plan(int y) implements Part {}
    /** The Arcane Convergence, turning, and the way to project it over the world. */
    record Structure() implements Part {}

    /**
     * @param parent the category this one is a part of, or null for those on the cover
     * @param children its own parts, listed before its entries
     * @param unknown how many more entries exist that the reader may not know anything about
     */
    record Category(String id, Icon icon, @Nullable Category parent, List<Category> children, List<Entry> entries, int unknown) {
        Component title() { return Component.translatable("grimoire.ancientarcana.category." + id); }
        Component description() { return Component.translatable("grimoire.ancientarcana.category." + id + ".desc"); }
    }

    record Entry(String id, Category category, Component title, Icon icon, List<Part> parts) {
        private Entry text(String key, Object... args) {
            parts.add(new Text(Component.translatable("grimoire.ancientarcana." + key, args)));
            return this;
        }

        private Entry with(Part part) {
            parts.add(part);
            return this;
        }

        /** Everything readable in the entry, items included. */
        private String searchable() {
            StringBuilder all = new StringBuilder(title.getString()).append(' ').append(category.title().getString());
            for (Part part : parts) {
                all.append(' ');
                if (part instanceof Text t) all.append(t.text.getString());
                else if (part instanceof Stat s) all.append(s.text.getString());
                else if (part instanceof Heading h) all.append(h.text.getString());
                else if (part instanceof Link l) all.append(l.text.getString());
                else if (part instanceof ItemRow row) row.stacks.forEach(s -> all.append(s.getHoverName().getString()).append(' '));
            }
            return " " + normalize(all.toString());
        }
    }

    /** Those on the cover. */
    final List<Category> categories = new ArrayList<>();

    /** @param magic what the reader knows; only decides about the unorthodox spells, the rest is open to everyone */
    /** @param creative everything can be cast, so nothing is kept secret */
    GrimoireBook(PlayerMagic magic, boolean creative) {
        Category basics = category("basics", Icon.of(ModItems.ANCIENT_GRIMOIRE.get()));
        entry(basics, "first_steps", Icon.of(Items.COMPASS)).text("first_steps.tower").text("first_steps.table").text("first_steps.learn");
        entry(basics, "mana", Icon.of(Items.LAPIS_LAZULI)).text("mana", AAConfig.BASE_MANA.get())
                .text("mana.regen", Ui.number(AAConfig.REGEN_FLAT.get()), Ui.number(AAConfig.REGEN_PERCENT.get() * 100));
        entry(basics, "casting", Icon.of(Items.BLAZE_ROD))
                .text("casting.controls", ClientSetup.SPELL_MENU.getTranslatedKeyMessage(), ClientSetup.CAST.getTranslatedKeyMessage())
                .text("casting.interact");
        entry(basics, "quick_cast", Icon.of(Items.FEATHER))
                .text("quick_cast.assign", ClientSetup.SPELL_MENU.getTranslatedKeyMessage()).text("quick_cast.keys", keyOf(0), keyOf(1), keyOf(2))
                .text("quick_cast.use").text("quick_cast.rules");
        entry(basics, "cooldown", Icon.of(Items.CLOCK)).text("cooldown");
        entry(basics, "channel", Icon.of(Items.END_CRYSTAL)).text("channel", Ui.number(AAConfig.CHANNEL_INTERVAL.get() / 20.0));

        Category progress = category("progress", Icon.of(Items.EXPERIENCE_BOTTLE));
        entry(progress, "learning", Icon.of(Items.WRITABLE_BOOK)).text("learning").text("learning.requirements").text("learning.tree");
        entry(progress, "practice", Icon.of(Items.AMETHYST_SHARD)).text("practice", Ui.number(AAConfig.PRACTICE_RATE.get() * 100));
        Entry study = entry(progress, "study", Icon.of(Items.BOOKSHELF)).text("study");
        List<Spell> byMana = Spells.taught().stream().sorted(Comparator.comparingInt(Spell::requiredMana)).toList();
        int bonus = -1;
        for (Spell spell : byMana) {
            if (spell.studyBonus() == bonus) continue;
            bonus = spell.studyBonus();
            study.text("study.line", spell.requiredMana(), bonus);
        }
        entry(progress, "limit", Icon.of(Items.NETHER_STAR)).text("limit", AAConfig.NATURAL_MANA_CAP.get());
        Entry path = entry(progress, "path", Icon.of(Items.FILLED_MAP)).text("path");
        int required = -1;
        for (Spell spell : byMana) {
            if (spell.requiredMana() != required) {
                required = spell.requiredMana();
                path.with(new Heading(Component.translatable("grimoire.ancientarcana.path.mana", required)));
            }
            path.with(new Link(spell.displayName(), id(spell)));
        }

        for (School school : School.TAUGHT) {
            List<Spell> spells = Spells.ofSchool(school);
            Category category = category(school.key(), Icon.of(school == School.DARKNESS ? spells.get(spells.size() - 1) : spells.get(school == School.ELEMENTAL ? 1 : 0)));
            for (Spell spell : spells) spell(category, spell);
            if (school == School.DARKNESS) catalysts(category);
        }
        unorthodox(magic, creative);

        Category items = category("items", Icon.of(ModItems.ANCIENT_SPELL_GLOVE.get()));
        entry(items, "grimoire", Icon.of(ModItems.ANCIENT_GRIMOIRE.get())).with(row(ModItems.ANCIENT_GRIMOIRE.get())).text("grimoire").text("grimoire.use");
        entry(items, "glove", Icon.of(ModItems.ANCIENT_SPELL_GLOVE.get())).with(row(ModItems.ANCIENT_SPELL_GLOVE.get()))
                .text("glove", percent(AAConfig.GLOVE_POWER.get() - 1), percent(AAConfig.GLOVE_RANGE.get() - 1)).text("glove.use");
        crafted(entry(items, "scriptorium", Icon.of(ModItems.ANCIENT_SCRIPTORIUM.get())).text("scriptorium").text("scriptorium.use"), "ancient_scriptorium").text("scriptorium.craft");
        ItemLike[] essences = ModItems.ESSENCES.values().stream().map(RegistryObject::get).toArray(ItemLike[]::new);
        entry(items, "essences", Icon.of(ModItems.ELEMENTAL_ESSENCE.get())).with(row(ModItems.ELEMENTAL_ESSENCE.get())).text("essences")
                .with(row(essences)).text("essences.pure").text("essences.use").with(link("temple"));
        crafted(entry(items, "crystal", Icon.of(ModItems.ELEMENTAL_CRYSTAL.get())).with(row(ModItems.ELEMENTAL_CRYSTAL.get())).text("crystal"), "elemental_crystal");
        entry(items, "fragment", Icon.of(ModItems.ELEMENTAL_FRAGMENT.get())).with(row(ModItems.ELEMENTAL_FRAGMENT.get())).text("fragment").text("fragment.where").with(link("temple"));
        entry(items, "core", Icon.of(ModItems.PRIMORDIAL_CORE.get())).with(row(ModItems.PRIMORDIAL_CORE.get())).text("core").text("core.use");
        crafted(entry(items, "offering", Icon.of(ModItems.PRIMORDIAL_OFFERING.get())).with(row(ModItems.PRIMORDIAL_OFFERING.get())).text("offering").text("offering.use"), "primordial_offering").with(link("temple"));
        entry(items, "temple_blocks", Icon.of(ModBlocks.ELEMENTAL_BRAZIER.get())).with(row(ModBlocks.ARCANE_BRICKS.get(), ModBlocks.ARCANE_TILES.get(), ModBlocks.PRIMORDIAL_STONE.get()))
                .text("temple_blocks").with(row(ModBlocks.RUNES.values().stream().map(RegistryObject::get).toArray(ItemLike[]::new))).text("temple_blocks.runes")
                .with(row(ModBlocks.ELEMENTAL_BRAZIER.get())).text("temple_blocks.brazier");

        entry(items, "light_materials", Icon.of(ModItems.RADIANT_ESSENCE.get())).with(row(ModItems.RADIANT_ESSENCE.get())).text("light_materials")
                .with(row(ModItems.SACRED_FEATHER.get())).text("light_materials.feather").with(row(ModItems.SANCTIFIED_FRAGMENT.get())).text("light_materials.fragment").with(link("sanctuary"));
        crafted(entry(items, "radiant_crystal", Icon.of(ModItems.RADIANT_CRYSTAL.get())).with(row(ModItems.RADIANT_CRYSTAL.get())).text("radiant_crystal"), "radiant_crystal").with(link("light_materials"));
        entry(items, "radiant_core", Icon.of(ModItems.RADIANT_CORE.get())).with(row(ModItems.RADIANT_CORE.get())).text("radiant_core").text("radiant_core.use");
        crafted(entry(items, "sacred_offering", Icon.of(ModItems.SACRED_OFFERING.get())).with(row(ModItems.SACRED_OFFERING.get())).text("sacred_offering").text("sacred_offering.use"), "sacred_offering").with(link("sanctuary"));
        entry(items, "sanctuary_blocks", Icon.of(ModBlocks.SACRED_BRAZIER.get())).with(row(ModBlocks.SANCTIFIED_STONE.get(), ModBlocks.SANCTIFIED_BRICKS.get(), ModBlocks.CRACKED_SANCTIFIED_BRICKS.get()))
                .text("sanctuary_blocks").with(row(ModBlocks.RADIANT_RUNE.get(), ModBlocks.SACRED_BRAZIER.get())).text("sanctuary_blocks.light");

        entry(items, "dark_materials", Icon.of(ModItems.DARK_ESSENCE.get())).with(row(ModItems.DARK_ESSENCE.get())).text("dark_materials")
                .with(row(ModItems.SOUL_SHARD.get())).text("dark_materials.shard").with(row(ModItems.CURSED_BONE.get())).text("dark_materials.bone")
                .with(row(ModItems.NECROTIC_FRAGMENT.get())).text("dark_materials.fragment").with(link("crypt"));
        crafted(entry(items, "soul_crystal", Icon.of(ModItems.SOUL_CRYSTAL.get())).with(row(ModItems.SOUL_CRYSTAL.get())).text("soul_crystal"), "soul_crystal").with(link("dark_materials"));
        entry(items, "soul_core", Icon.of(ModItems.SOUL_CORE.get())).with(row(ModItems.SOUL_CORE.get())).text("soul_core").text("soul_core.use");
        crafted(entry(items, "necrotic_offering", Icon.of(ModItems.NECROTIC_OFFERING.get())).with(row(ModItems.NECROTIC_OFFERING.get())).text("necrotic_offering").text("necrotic_offering.use"), "necrotic_offering").with(link("crypt"));
        entry(items, "crypt_blocks", Icon.of(ModBlocks.SOUL_BRAZIER.get())).with(row(ModBlocks.NECROTIC_STONE.get(), ModBlocks.NECROTIC_BRICKS.get(), ModBlocks.CRACKED_NECROTIC_BRICKS.get()))
                .text("crypt_blocks").with(row(ModBlocks.SOUL_RUNE.get(), ModBlocks.SOUL_BRAZIER.get())).text("crypt_blocks.light")
                .with(row(ModBlocks.FUNERARY_SARCOPHAGUS.get(), ModBlocks.ANCIENT_SARCOPHAGUS.get())).text("crypt_blocks.sarcophagus");

        Category weapons = category("weapons", Icon.of(ModItems.FLAMEBRAND.get()));
        Category light = part(weapons, "light_weapons", Icon.of(ModItems.SUNBLADE.get())), elemental = part(weapons, "elemental_weapons", Icon.of(ModItems.FLAMEBRAND.get())),
                dark = part(weapons, "dark_weapons", Icon.of(ModItems.SOULREAPER.get()));
        for (var weapon : ModItems.LIGHT_WEAPONS) abilityWeapon(light, weapon.getId().getPath(), weapon.get(), "radiant_crystal", "light_materials");
        for (var weapon : ModItems.DARK_WEAPONS) abilityWeapon(dark, weapon.getId().getPath(), weapon.get(), "soul_crystal", "dark_materials");
        for (var weapon : ModItems.WEAPONS) weapon(elemental, weapon.getId().getPath(), weapon.get());

        armors();

        Category structures = category("structures", Icon.of(Items.CRACKED_STONE_BRICKS));
        entry(structures, "tower", Icon.of(Items.CRACKED_STONE_BRICKS)).text("tower").text("tower.climb")
                .with(new PageBreak()).with(new Heading(Component.translatable("grimoire.ancientarcana.treasure")))
                .text("tower.always").with(row(ModItems.ANCIENT_GRIMOIRE.get())).text("tower.maybe").with(row(ModItems.ANCIENT_SPELL_GLOVE.get()));
        entry(structures, "temple", Icon.of(ModBlocks.RUNES.get(Affinity.FIRE).get())).text("temple").text("temple.wings").text("temple.creatures").text("temple.seals").text("temple.secrets")
                .with(new Heading(Component.translatable("grimoire.ancientarcana.treasure"))).text("temple.treasure")
                .with(row(ModItems.ELEMENTAL_ESSENCE.get(), ModItems.ELEMENTAL_FRAGMENT.get(), ModItems.ELEMENTAL_CRYSTAL.get())).with(row(essences))
                .with(link("essences")).with(link("fragment")).with(link("crystal"));
        entry(structures, "sanctuary", Icon.of(ModBlocks.RADIANT_RUNE.get())).text("sanctuary").text("sanctuary.wings").text("sanctuary.creatures").text("sanctuary.bell").text("sanctuary.secrets")
                .with(new Heading(Component.translatable("grimoire.ancientarcana.treasure"))).text("sanctuary.treasure")
                .with(row(ModItems.RADIANT_ESSENCE.get(), ModItems.SACRED_FEATHER.get(), ModItems.SANCTIFIED_FRAGMENT.get(), ModItems.RADIANT_CRYSTAL.get()))
                .with(link("light_materials")).with(link("radiant_crystal"));
        entry(structures, "crypt", Icon.of(ModBlocks.SOUL_RUNE.get())).text("crypt").text("crypt.levels").text("crypt.creatures").text("crypt.sarcophagi").text("crypt.sleeper").text("crypt.secrets")
                .with(new Heading(Component.translatable("grimoire.ancientarcana.treasure"))).text("crypt.treasure")
                .with(row(ModItems.DARK_ESSENCE.get(), ModItems.SOUL_SHARD.get(), ModItems.CURSED_BONE.get(), ModItems.NECROTIC_FRAGMENT.get(), ModItems.SOUL_CRYSTAL.get()))
                .with(link("dark_materials")).with(link("soul_crystal"));

        if (creative || magic.knowsBeyond()) beyond();
        if (creative || magic.knowsAscendance()) ascendance();

        category(INDEX, Icon.of(Items.SPYGLASS));
    }

    // ------------------------------------------------------------------ entries

    private Category category(String id, Icon icon) {
        return category(id, icon, 0);
    }

    private Category category(String id, Icon icon, int unknown) {
        Category category = new Category(id, icon, null, new ArrayList<>(), new ArrayList<>(), unknown);
        categories.add(category);
        return category;
    }

    private static Category part(Category parent, String id, Icon icon) {
        Category category = new Category(id, icon, parent, new ArrayList<>(), new ArrayList<>(), 0);
        parent.children.add(category);
        return category;
    }

    private static Entry add(Category category, String id, Component title, Icon icon) {
        Entry entry = new Entry(id, category, title, icon, new ArrayList<>());
        category.entries.add(entry);
        return entry;
    }

    private static Entry entry(Category category, String id, Icon icon) {
        return add(category, id, Component.translatable("grimoire.ancientarcana." + id + ".title"), icon);
    }

    static String id(Spell spell) { return "spell/" + spell.id().getPath(); }

    /** The last chapter, for those who have found the three hearts or seen them converge. */
    private void beyond() {
        Category beyond = category("beyond", Icon.of(BeyondBlocks.CONVERGENCE_ALTAR.get()));
        Entry ritual = entry(beyond, "convergence", Icon.of(BeyondBlocks.CONVERGENCE_ALTAR.get())).text("convergence").with(new Structure()).with(new PageBreak())
                .with(new Heading(Component.translatable("grimoire.ancientarcana.convergence.ritual")))
                .with(row(ModItems.PRIMORDIAL_CORE.get(), ModItems.RADIANT_CORE.get(), ModItems.SOUL_CORE.get(), ModItems.ARCANE_CATALYST.get())).text("convergence.cores").text("convergence.catalyst").text("convergence.touch").text("convergence.time").text("convergence.where");
        for (String entry : new String[]{"circle", "ghost", "catalyst", "altar", "pedestal", "circle_blocks", "rift"}) ritual.with(link(entry));

        Entry circle = entry(beyond, "circle", Icon.of(BeyondBlocks.CONVERGENCE_RUNE.get())).text("circle").text("circle.facing").with(new PageBreak())
                .with(new Heading(Component.translatable("grimoire.ancientarcana.circle.materials")))
                .with(new ItemRow(java.util.Arrays.stream(ConvergenceStructure.Kind.values()).map(kind -> new ItemStack(kind.block())).toList()));
        for (ConvergenceStructure.Kind kind : ConvergenceStructure.Kind.values()) circle.with(new Centered(Component.literal(ConvergenceStructure.CIRCLE.count(kind) + "\u00d7 ").append(kind.block().getName())));
        circle.text("circle.pedestals").text("circle.free");
        ConvergenceStructure.CIRCLE.parts().stream().mapToInt(p -> p.offset().getY()).distinct().sorted().forEach(y ->
                circle.with(new PageBreak()).with(new Heading(Component.translatable("grimoire.ancientarcana.circle.layer" + (y + 3)))).with(new Plan(y)).with(new Centered(Component.translatable("grimoire.ancientarcana.circle.entrance"))));
        circle.with(new PageBreak()).with(new Structure()).with(link("ghost")).with(link("circle_blocks"));
        entry(beyond, "ghost", Icon.of(Items.ENDER_EYE)).text("ghost").text("ghost.height").text("ghost.progress").with(new Structure());
        crafted(entry(beyond, "catalyst", Icon.of(ModItems.ARCANE_CATALYST.get())).with(row(ModItems.ARCANE_CATALYST.get())).text("catalyst"), "arcane_catalyst")
                .with(link("crystal")).with(link("radiant_crystal")).with(link("soul_crystal")).with(link("convergence"));
        crafted(entry(beyond, "altar", Icon.of(BeyondBlocks.CONVERGENCE_ALTAR.get())).with(row(BeyondBlocks.CONVERGENCE_ALTAR.get())).text("altar").text("altar.use"), "convergence_altar")
                .with(link("crystal")).with(link("radiant_crystal")).with(link("soul_crystal")).with(link("convergence"));
        crafted(entry(beyond, "pedestal", Icon.of(BeyondBlocks.CORE_PEDESTAL.get())).with(row(BeyondBlocks.CORE_PEDESTAL.get())).text("pedestal"), "core_pedestal").with(link("convergence"));
        Entry blocks = crafted(entry(beyond, "circle_blocks", Icon.of(BeyondBlocks.CONVERGENCE_BRICKS.get()))
                .with(row(BeyondBlocks.CONVERGENCE_STONE.get(), BeyondBlocks.CONVERGENCE_BRICKS.get(), BeyondBlocks.CONVERGENCE_RUNE.get(), BeyondBlocks.CONVERGENCE_PILLAR.get(), BeyondBlocks.CONVERGENCE_SLAB.get())).text("circle_blocks"), "convergence_stone");
        for (String recipe : new String[]{"convergence_bricks", "convergence_rune", "convergence_pillar", "convergence_slab"}) blocks.with(new Recipe(AncientArcana.id(recipe)));
        blocks.with(link("circle"));
        entry(beyond, "rift", Icon.of(Items.ENDER_PEARL)).text("rift").text("rift.link").text("rift.repair").text("rift.altar").text("rift.old").text("rift.bound").with(link("sigil"));
        crafted(entry(beyond, "sigil", Icon.of(ModItems.RETURN_SIGIL.get())).with(row(ModItems.RETURN_SIGIL.get())).text("sigil").text("sigil.where"), "return_sigil").with(link("rift"));
        entry(beyond, "lands", Icon.of(BeyondBlocks.ARCANE_GRASS_BLOCK.get())).text("lands").text("lands.plains").text("lands.grove").text("lands.highlands").text("lands.basin").with(link("beyond_ores")).with(link("beyond_blocks"));
        entry(beyond, "beyond_ores", Icon.of(ModItems.RAW_ARCANIUM.get())).with(row(BeyondBlocks.ARCANIUM_ORE.get(), ModItems.RAW_ARCANIUM.get(), ModItems.ARCANIUM_INGOT.get())).text("beyond_ores.arcanium")
                .with(row(BeyondBlocks.AETHERIUM_ORE.get(), ModItems.RAW_AETHERIUM.get(), ModItems.AETHERIUM_INGOT.get())).text("beyond_ores.aetherium").text("beyond_ores.use").with(link("convergent_alloy"));
        entry(beyond, "beyond_blocks", Icon.of(BeyondBlocks.ASTRAL_SAPLING.get())).with(row(BeyondBlocks.ARCANE_STONE.get(), BeyondBlocks.ARCANE_STONE_BRICKS.get(), BeyondBlocks.POLISHED_ARCANE_STONE.get(), BeyondBlocks.VOIDSTONE.get(), BeyondBlocks.VOIDSTONE_BRICKS.get()))
                .text("beyond_blocks").with(row(BeyondBlocks.ASTRAL_LOG.get(), BeyondBlocks.ASTRAL_PLANKS.get(), BeyondBlocks.ASTRAL_SAPLING.get(), BeyondBlocks.STARBLOOM.get(), BeyondBlocks.TWILIGHT_FERN.get())).text("beyond_blocks.wood")
                .with(row(BeyondBlocks.ARCANE_CRYSTAL_CLUSTER.get(), ModItems.ARCANE_SHARD.get(), BeyondBlocks.ARCANE_CRYSTAL_BLOCK.get())).text("beyond_blocks.crystal");
        citadel(part(beyond, "citadel_part", Icon.of(CitadelBlocks.TRIUNE_RUNE.get())));
        Category blades = part(beyond, "beyond_weapons", Icon.of(ModItems.AETHERIUM_BLADE.get()));
        abilityWeapon(blades, "arcanium_blade", ModItems.ARCANIUM_BLADE.get(), "beyond_ores", "citadel_materials");
        abilityWeapon(blades, "aetherium_blade", ModItems.AETHERIUM_BLADE.get(), "convergent_alloy", "citadel_materials");
        arcaneArmor(part(beyond, "arcanium_armor", Icon.of(ModItems.ARCANE_ARMOR.get(ArcaneArmorItem.Tier.ARCANIUM).get(ArmorItem.Type.CHESTPLATE).get())), ArcaneArmorItem.Tier.ARCANIUM, "beyond_ores", "citadel_materials");
        arcaneArmor(part(beyond, "aetherium_armor", Icon.of(ModItems.ARCANE_ARMOR.get(ArcaneArmorItem.Tier.AETHERIUM).get(ArmorItem.Type.CHESTPLATE).get())), ArcaneArmorItem.Tier.AETHERIUM, "convergent_alloy", "citadel_materials");
    }

    /** Where it is, what is found there and what that becomes. Nothing about how its master fights: that is for the reader to find out. */
    private static void citadel(Category category) {
        ItemLike[] remains = {ModItems.ARCANE_ESSENCE.get(), ModItems.CITADEL_FRAGMENT.get(), ModItems.RIFT_CRYSTAL.get()};
        entry(category, "citadel", Icon.of(CitadelBlocks.CHISELED_CITADEL_BRICKS.get())).text("citadel").text("citadel.regions").text("citadel.master").text("citadel.advice")
                .with(new Heading(Component.translatable("grimoire.ancientarcana.treasure"))).text("citadel.treasure").with(row(remains)).with(row(ModItems.ARCANIUM_INGOT.get(), ModItems.AETHERIUM_INGOT.get(), ModItems.CONVERGENT_ALLOY.get()))
                .with(link("citadel_creatures")).with(link("citadel_materials")).with(link("throne"));
        entry(category, "citadel_creatures", Icon.of(ModItems.RIFT_CRYSTAL.get())).text("citadel_creatures.wraith").text("citadel_creatures.sentinel").text("citadel_creatures.mage").text("citadel_creatures.colossus").text("citadel_creatures.nature").with(link("citadel_materials"));
        entry(category, "citadel_materials", Icon.of(ModItems.CITADEL_FRAGMENT.get())).with(row(remains[0])).text("citadel_materials").with(row(remains[1])).text("citadel_materials.fragment").with(row(remains[2])).text("citadel_materials.crystal").with(link("citadel")).with(link("convergent_alloy"));
        crafted(entry(category, "convergent_alloy", Icon.of(ModItems.CONVERGENT_ALLOY.get())).with(row(ModItems.CONVERGENT_ALLOY.get())).text("convergent_alloy"), "convergent_alloy").with(link("beyond_ores")).with(link("citadel_materials"));
        Entry throne = crafted(entry(category, "throne", Icon.of(CitadelBlocks.THRONE_OF_CONVERGENCE.get())).with(row(CitadelBlocks.THRONE_OF_CONVERGENCE.get())).text("throne").text("throne.elsewhere"), "throne_of_convergence");
        throne.with(link("arcanist_offering")).with(link("citadel_blocks"));
        crafted(entry(category, "arcanist_offering", Icon.of(ModItems.ARCANIST_OFFERING.get())).with(row(ModItems.ARCANIST_OFFERING.get())).text("arcanist_offering").text("arcanist_offering.use"), "arcanist_offering")
                .with(link("throne")).with(link("crystal")).with(link("radiant_crystal")).with(link("soul_crystal"));
        Entry blocks = crafted(entry(category, "citadel_blocks", Icon.of(CitadelBlocks.CITADEL_BRICKS.get())).with(row(CitadelBlocks.CITADEL_STONE.get(), CitadelBlocks.CITADEL_BRICKS.get(), CitadelBlocks.CRACKED_CITADEL_BRICKS.get(), CitadelBlocks.CHISELED_CITADEL_BRICKS.get()))
                .text("citadel_blocks").with(row(CitadelBlocks.TRIUNE_RUNE.get(), CitadelBlocks.ARCANE_SPIRE.get())).text("citadel_blocks.light"), "citadel_stone");
        for (String recipe : new String[]{"citadel_bricks", "triune_rune", "arcane_spire"}) blocks.with(new Recipe(AncientArcana.id(recipe)));
    }

    /** For whoever has seen the First Arcanist fall, or holds the heart of one. */
    private void ascendance() {
        Category category = category("ascendance", Icon.of(ModItems.HEART_OF_THE_FIRST_ARCANIST.get()));
        entry(category, "arcane_heart", Icon.of(ModItems.HEART_OF_THE_FIRST_ARCANIST.get())).with(row(ModItems.HEART_OF_THE_FIRST_ARCANIST.get())).text("arcane_heart").text("arcane_heart.use").with(link("transcendent_matrix")).with(link("arcanist_offering"));
        crafted(entry(category, "transcendent_matrix", Icon.of(ModItems.TRANSCENDENT_MATRIX.get())).with(row(ModItems.TRANSCENDENT_MATRIX.get())).text("transcendent_matrix"), "transcendent_matrix").with(link("arcane_heart")).with(link("convergent_alloy"));
        GodslayerItem sword = ModItems.GODSLAYER.get();
        Entry entry = add(category, "godslayer", sword.getDescription(), Icon.of(sword)).with(row(sword)).text("weapon.godslayer").text("weapon.godslayer.craft");
        numbers(entry, sword);
        entry.with(new PageBreak()).with(new Heading(Component.translatable("grimoire.ancientarcana.weapon.passive"))).with(new Text(sword.passive()))
                .with(new PageBreak()).with(new Heading(sword.abilityName())).with(new Text(sword.abilityDescription())).with(new Text(sword.abilityCost()))
                .with(new PageBreak()).with(new Heading(GodslayerItem.secondName())).with(new Text(GodslayerItem.secondDescription())).with(new Text(GodslayerItem.secondCost()))
                .with(new Text(GodslayerItem.fixed())).text("weapon.godslayer.key", ClientSetup.ABILITY.getTranslatedKeyMessage());
        crafted(entry, "godslayer").with(link("transcendent_matrix"));
        arcaneArmor(category, ArcaneArmorItem.Tier.TRANSCENDENT, "transcendent_matrix", "transcendent_ward");
        entry(category, "transcendent_ward", Icon.of(Items.ELYTRA)).text("transcendent_ward").text("transcendent_ward.flight").text("transcendent_ward.limits").with(link("transcendent_set"));
    }

    /**
     * The secret section: outside creative, absent until the reader knows one of its spells, and then without a word about the others.
     * What Minor Inconvenience does must never be written here.
     */
    private void unorthodox(PlayerMagic magic, boolean creative) {
        List<Spell> all = Spells.ofSchool(School.UNORTHODOX), known = all.stream().filter(s -> creative || magic.knows(s)).toList();
        if (known.isEmpty()) return;
        Category category = category(School.UNORTHODOX.key(), Icon.of(ModItems.ANCIENT_UNORTHODOX_THOME.get()), all.size() - known.size());
        for (Spell spell : known) heading(category, spell).text("unorthodox.origin");
    }

    /** What every spell has: portrait, description, cost and cooldown. */
    private static Entry heading(Category category, Spell spell) {
        Entry entry = add(category, id(spell), spell.displayName(), Icon.of(spell)).with(new Portrait(spell)).with(new Text(spell.description()))
                .with(new Stat(Ui.costText(spell))).with(new Stat(Component.translatable("screen.ancientarcana.cooldown", Ui.time(spell.cooldownSeconds()))));
        if (spell.isChanneled()) entry.with(new Link(Component.translatable("grimoire.ancientarcana.channeled"), "channel"));
        return entry;
    }

    private static void spell(Category category, Spell spell) {
        Entry entry = heading(category, spell);
        if (spell.id().getPath().equals("raise_dead")) entry.with(new Link(Component.translatable("grimoire.ancientarcana.catalysts.title"), "catalysts"));

        entry.with(new PageBreak()).with(new Heading(Component.translatable("grimoire.ancientarcana.to_learn")))
                .text("requires_mana", spell.requiredMana()).with(new ItemRow(spell.ingredients()));
        List<Spell> before = spell.prerequisites().stream().map(Spells::get).filter(Objects::nonNull).toList();
        links(entry, "requires", before);
        links(entry, "leads_to", Spells.taught().stream().filter(s -> s.prerequisites().contains(spell.id())).toList());
        entry.with(new Text(Component.translatable("screen.ancientarcana.study_bonus", spell.studyBonus())));
    }

    private static void links(Entry entry, String heading, List<Spell> spells) {
        if (spells.isEmpty()) return;
        entry.with(new Heading(Component.translatable("grimoire.ancientarcana." + heading)));
        for (Spell spell : spells) entry.with(new Link(spell.displayName(), id(spell)));
    }

    private static void catalysts(Category category) {
        Entry entry = entry(category, "catalysts", Icon.of(Items.SKELETON_SKULL)).with(row(Items.SKELETON_SKULL, Items.ZOMBIE_HEAD))
                .text(AAConfig.CATALYST_EACH_CAST.get() ? "catalysts.each_cast" : "catalysts.permanent");
        Spell raise = Spells.get(AncientArcana.id("raise_dead"));
        if (raise == null) return;
        entry.text("catalysts.cost", Ui.number(raise.manaCost()), Ui.number(raise.param("duration_seconds"))).with(new Link(raise.displayName(), id(raise)));
    }

    private static Link link(String entry) { return new Link(Component.translatable("grimoire.ancientarcana." + entry + ".title"), entry); }

    /** Adds the recipe of an item, on a page of its own. */
    private static Entry crafted(Entry entry, String recipe) {
        return entry.with(new PageBreak()).with(new Heading(Component.translatable("grimoire.ancientarcana.recipe"))).with(new Recipe(AncientArcana.id(recipe)));
    }

    private static void weapon(Category category, String id, ElementalWeaponItem weapon) {
        Entry entry = add(category, id, weapon.getDescription(), Icon.of(weapon)).with(row(weapon)).text("weapon." + id).with(new Text(weapon.description()));
        crafted(entry, id).with(link("crystal")).with(link("fragment")).with(link("essences"));
    }

    /** Its numbers are the attributes of the item and the config of its ability. */
    private static void abilityWeapon(Category category, String id, Item weapon, String crystal, String materials) {
        Entry entry = add(category, id, weapon.getDescription(), Icon.of(weapon)).with(row(weapon)).text("weapon." + id);
        numbers(entry, weapon);
        if (weapon instanceof ActiveAbility ability) {
            entry.with(new Heading(Component.translatable("grimoire.ancientarcana.weapon.passive"))).with(new Text(ability.passive()))
                    .with(new PageBreak()).with(new Heading(ability.abilityName())).with(new Text(ability.abilityDescription())).with(new Text(ability.abilityCost()))
                    .with(new Text(Component.translatable("ability.ancientarcana." + ability.keyHint(), ClientSetup.ABILITY.getTranslatedKeyMessage())));
        }
        crafted(entry, id).with(link(crystal)).with(link(materials));
    }

    private static void numbers(Entry entry, Item weapon) {
        ItemStack stack = new ItemStack(weapon);
        var attributes = weapon.getAttributeModifiers(EquipmentSlot.MAINHAND, stack);
        if (attributes.containsKey(Attributes.ATTACK_DAMAGE)) {
            bullet(entry, Component.translatable("grimoire.ancientarcana.weapon.damage", Ui.number(1 + sum(attributes.get(Attributes.ATTACK_DAMAGE)))));
            bullet(entry, Component.translatable("grimoire.ancientarcana.weapon.speed", Ui.number(Math.round((4 + sum(attributes.get(Attributes.ATTACK_SPEED))) * 100) / 100.0)));
        }
        durability(entry, stack);
    }

    private static Component keyOf(int quickSlot) {
        return ClientSetup.QUICK_CAST[quickSlot].isUnbound() ? Component.translatable("screen.ancientarcana.quick_cast.unbound") : ClientSetup.QUICK_CAST[quickSlot].getTranslatedKeyMessage();
    }

    private static void durability(Entry entry, ItemStack stack) {
        bullet(entry, stack.isDamageableItem() ? Component.translatable("grimoire.ancientarcana.armor_durability", stack.getMaxDamage()) : Component.translatable("item.ancientarcana.indestructible"));
    }

    private static double sum(java.util.Collection<AttributeModifier> modifiers) { return modifiers.stream().mapToDouble(AttributeModifier::getAmount).sum(); }

    // ------------------------------------------------------------------ armors

    /** One part per set of armor. */
    private void armors() {
        ElementalArmorItem[] pieces = ModItems.ELEMENTAL_ARMOR.values().stream().map(RegistryObject::get).toArray(ElementalArmorItem[]::new);
        Icon icon = Icon.of(ModItems.ELEMENTAL_ARMOR.get(ArmorItem.Type.CHESTPLATE).get());
        Category armors = category("armors", icon);
        elementalArmor(part(armors, "elemental_armor", icon), pieces);
        attunedArmor(part(armors, "seraphic_armor", Icon.of(ModItems.SERAPHIC_ARMOR.get(ArmorItem.Type.CHESTPLATE).get())), ModItems.SERAPHIC_ARMOR.values(), "radiant_crystal", "light_materials", "sanctuary");
        attunedArmor(part(armors, "necromancer_armor", Icon.of(ModItems.NECROMANCER_ARMOR.get(ArmorItem.Type.CHESTPLATE).get())), ModItems.NECROMANCER_ARMOR.values(), "soul_crystal", "dark_materials", "crypt");
    }

    private static void elementalArmor(Category category, ElementalArmorItem[] pieces) {
        double resistance = 0, knockback = 0, toughness = 0;
        int defense = 0;
        for (ElementalArmorItem piece : pieces) {
            resistance += piece.resistance();
            knockback += piece.getMaterial().getKnockbackResistance();
            toughness += piece.getToughness();
            defense += piece.getDefense();
        }
        entry(category, "armor_about", Icon.of(ModItems.ANCIENT_GRIMOIRE.get())).with(row(pieces)).text("armor_about").text("armor_about.use").text("armor_about.craft")
                .with(link("crystal")).with(link("fragment")).with(link("essences")).with(link("temple"));
        entry(category, "armor_resistance", Icon.of(ModItems.ELEMENTAL_CRYSTAL.get())).text("armor_resistance").text("armor_resistance.vanilla").text("armor_resistance.physical")
                .text("armor_resistance.total", ElementalArmorItem.percent(resistance));
        for (ElementalArmorItem piece : pieces) piece(category, piece);

        Entry set = entry(category, "armor_set", Icon.of(Items.NETHER_STAR)).with(row(pieces)).text("armor_set").with(new PageBreak()).with(new Heading(ElementalArmorItem.setName()));
        ElementalArmorItem.setBonuses().forEach(bonus -> set.with(new Text(bonus)));
        set.with(new PageBreak()).with(new Heading(Component.translatable("grimoire.ancientarcana.armor_set.total")));
        protection(set, defense, toughness, knockback, "elemental_resistance", resistance);
        set.with(new PageBreak()).with(new Heading(Component.translatable("grimoire.ancientarcana.armor_set.magic")));
        bullet(set, Component.translatable("grimoire.ancientarcana.armor_set.power",
                ElementalArmorItem.percent(AAConfig.armorValue("helmet_elemental_power") + AAConfig.armorValue("set_elemental_power"))));
        bullet(set, Component.translatable("grimoire.ancientarcana.armor_set.mana", Ui.number(AAConfig.armorValue("leggings_max_mana")), ElementalArmorItem.percent("set_mana_regen")));
        bullet(set, Component.translatable("grimoire.ancientarcana.armor_set.cooldown", ElementalArmorItem.percent("set_cooldown_recovery")));
        bullet(set, ModItems.ELEMENTAL_ARMOR.get(ArmorItem.Type.BOOTS).get().bonusDescription());
    }

    /** @param crystal @param materials @param place entries about what it is made of and where that is found */
    private static void attunedArmor(Category category, Collection<? extends RegistryObject<? extends AttunedArmorItem>> armor, String crystal, String materials, String place) {
        AttunedArmorItem[] pieces = armor.stream().map(RegistryObject::get).toArray(AttunedArmorItem[]::new);
        String name = pieces[0].set(), resisted = pieces[0].resisted();
        double resistance = 0, knockback = 0, toughness = 0;
        int defense = 0;
        for (AttunedArmorItem piece : pieces) {
            resistance += piece.resistance();
            knockback += piece.getMaterial().getKnockbackResistance();
            toughness += piece.getToughness();
            defense += piece.getDefense();
        }
        entry(category, name + "_about", Icon.of(ModItems.ANCIENT_GRIMOIRE.get())).with(row(pieces)).text(name + "_about").text(name + "_about.use").text(name + "_about.craft")
                .with(link(crystal)).with(link(materials)).with(link(place));
        entry(category, name + "_resistance", Icon.of(pieces[0].getMaterial().getRepairIngredient().getItems()[0].getItem())).text(name + "_resistance").text("armor_resistance.total", ElementalArmorItem.percent(resistance));
        for (AttunedArmorItem piece : pieces) {
            String id = name + "_" + piece.getType().getName();
            Entry entry = add(category, id, piece.getDescription(), Icon.of(piece)).with(row(piece)).text(name + "_piece." + piece.getType().getName())
                    .with(new Heading(piece.bonusName())).with(new Text(piece.bonusDescription()))
                    .with(new PageBreak()).with(new Heading(Component.translatable("grimoire.ancientarcana.armor_protection")));
            protection(entry, piece.getDefense(), piece.getToughness(), piece.getMaterial().getKnockbackResistance(), resisted, piece.resistance());
            bullet(entry, Component.translatable("grimoire.ancientarcana.armor_durability", new ItemStack(piece).getMaxDamage()));
            crafted(entry, id).with(link(name + "_set"));
        }
        Entry set = entry(category, name + "_set", Icon.of(Items.NETHER_STAR)).with(row(pieces)).text("armor_set").with(new PageBreak()).with(new Heading(pieces[0].setName()));
        pieces[0].setBonuses().forEach(bonus -> set.with(new Text(bonus)));
        set.with(new PageBreak()).with(new Heading(Component.translatable("grimoire.ancientarcana.armor_set.total")));
        protection(set, defense, toughness, knockback, resisted, resistance);
        set.with(new PageBreak()).with(new Heading(Component.translatable("grimoire.ancientarcana.armor_set.magic")));
        bullet(set, Component.translatable("grimoire.ancientarcana." + name + "_set.power", ElementalArmorItem.percent(pieces[0].totalPower())));
        bullet(set, Component.translatable("grimoire.ancientarcana.armor_set.mana", Ui.number(pieces[0].value("leggings_max_mana")), ElementalArmorItem.percent(pieces[0].value("set_mana_regen"))));
        bullet(set, Component.translatable("grimoire.ancientarcana." + name + "_set.cooldown", ElementalArmorItem.percent(pieces[0].value("set_cooldown_recovery"))));
        for (AttunedArmorItem piece : pieces) if (piece.getType() == ArmorItem.Type.BOOTS) bullet(set, piece.bonusDescription());
    }

    /** @param first @param second entries about what it is made of */
    private static void arcaneArmor(Category category, ArcaneArmorItem.Tier tier, String first, String second) {
        ArcaneArmorItem[] pieces = ModItems.ARCANE_ARMOR.get(tier).values().stream().map(RegistryObject::get).toArray(ArcaneArmorItem[]::new);
        double resistance = tier.set(ArcaneArmorItem.MAGIC), knockback = 0, toughness = 0;
        int defense = 0;
        for (ArcaneArmorItem piece : pieces) {
            resistance += piece.bonus(ArcaneArmorItem.MAGIC);
            knockback += piece.getMaterial().getKnockbackResistance();
            toughness += piece.getToughness();
            defense += piece.getDefense();
        }
        Entry about = entry(category, tier.id() + "_about", Icon.of(ModItems.ANCIENT_GRIMOIRE.get())).with(row(pieces)).text(tier.id() + "_about").text(tier.id() + "_about.craft");
        if (tier == ArcaneArmorItem.Tier.TRANSCENDENT) about.text("transcendent_about.wear");
        about.with(link(first)).with(link(second));
        for (ArcaneArmorItem piece : pieces) {
            String id = tier.id() + "_" + piece.getType().getName();
            Entry entry = add(category, id, piece.getDescription(), Icon.of(piece)).with(row(piece));
            protection(entry, piece.getDefense(), piece.getToughness(), piece.getMaterial().getKnockbackResistance(), "magic_resistance", piece.bonus(ArcaneArmorItem.MAGIC));
            durability(entry, new ItemStack(piece));
            entry.with(new PageBreak()).with(new Heading(Component.translatable("grimoire.ancientarcana.arcane_piece.gives")));
            for (String bonus : new String[]{ArcaneArmorItem.HEALTH, ArcaneArmorItem.SPEED}) if (piece.bonus(bonus) != 0) bullet(entry, ArcaneArmorItem.describe(bonus, piece.bonus(bonus)));
            piece.bonuses().forEach(bonus -> bullet(entry, bonus));
            crafted(entry, id).with(link(tier.id() + "_set"));
        }
        Entry set = entry(category, tier.id() + "_set", Icon.of(Items.NETHER_STAR)).with(row(pieces)).text("armor_set").with(new PageBreak()).with(new Heading(tier.setName()));
        tier.setBonuses().forEach(bonus -> bullet(set, bonus));
        set.with(new PageBreak()).with(new Heading(Component.translatable("grimoire.ancientarcana.armor_set.total")));
        protection(set, defense, toughness, knockback, "magic_resistance", resistance);
        for (String bonus : new String[]{ArcaneArmorItem.DAMAGE, ArcaneArmorItem.HEALTH, ArcaneArmorItem.MANA, ArcaneArmorItem.POWER, ArcaneArmorItem.REGEN, ArcaneArmorItem.COOLDOWN}) {
            double sum = tier.set(bonus);
            for (ArcaneArmorItem piece : pieces) sum += piece.bonus(bonus);
            if (sum != 0) bullet(set, ArcaneArmorItem.describe(bonus, sum));
        }
    }

    private static void piece(Category category, ElementalArmorItem piece) {
        String id = "elemental_" + piece.getType().getName();
        Entry entry = add(category, id, piece.getDescription(), Icon.of(piece)).with(row(piece)).text("armor_piece." + piece.getType().getName())
                .with(new Heading(piece.bonusName())).with(new Text(piece.bonusDescription()))
                .with(new PageBreak()).with(new Heading(Component.translatable("grimoire.ancientarcana.armor_protection")));
        protection(entry, piece.getDefense(), piece.getToughness(), piece.getMaterial().getKnockbackResistance(), "elemental_resistance", piece.resistance());
        bullet(entry, Component.translatable("grimoire.ancientarcana.armor_durability", new ItemStack(piece).getMaxDamage()));
        crafted(entry, id).with(link("armor_set"));
    }

    private static void protection(Entry entry, int defense, double toughness, double knockback, String resisted, double resistance) {
        stat(entry, "attribute.name.generic.armor", Ui.number(defense));
        stat(entry, "attribute.name.generic.armor_toughness", Ui.number(toughness));
        stat(entry, "attribute.name.generic.knockback_resistance", ElementalArmorItem.percent(knockback));
        stat(entry, "attribute.name.ancientarcana." + resisted, ElementalArmorItem.percent(resistance));
    }

    /** A value under the name the game itself gives to it. */
    private static void stat(Entry entry, String name, String value) {
        bullet(entry, Component.translatable(name).append(": " + value));
    }

    /** Marked, because many of these are longer than a line. */
    private static void bullet(Entry entry, Component text) { entry.with(new Stat(Component.literal("• ").append(text))); }

    private static ItemRow row(ItemLike... items) {
        return new ItemRow(java.util.Arrays.stream(items).map(ItemStack::new).toList());
    }

    private static String percent(double fraction) {
        return Ui.number(Math.round(fraction * 1000) / 10.0) + "%";
    }

    // ------------------------------------------------------------------ lookup

    /** The categories and everything inside them. */
    private static Stream<Category> all(List<Category> categories) {
        return categories.stream().flatMap(c -> Stream.concat(Stream.of(c), all(c.children)));
    }

    @Nullable
    Category category(String id) {
        return all(categories).filter(c -> c.id.equals(id)).findFirst().orElse(null);
    }

    @Nullable
    Entry entry(String id) {
        return entries().stream().filter(e -> e.id.equals(id)).findFirst().orElse(null);
    }

    List<Entry> entries() {
        return all(categories).flatMap(c -> c.entries.stream()).toList();
    }

    int unknown() { return all(categories).mapToInt(Category::unknown).sum(); }

    /** Entries with words starting like every word typed, matching titles first. Case and accents are ignored. */
    List<Entry> search(String query) {
        String wanted = normalize(query).trim();
        if (wanted.isEmpty()) return entries().stream().sorted(Comparator.comparing(e -> normalize(e.title.getString()))).toList();
        String[] words = wanted.split("\\s+");
        return entries().stream().filter(e -> {
            String text = e.searchable();
            for (String word : words) if (!text.contains(" " + word)) return false;
            return true;
        }).sorted(Comparator.comparingInt((Entry e) -> (" " + normalize(e.title.getString())).contains(" " + wanted) ? 0 : 1)).toList();
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ");
    }
}
