package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.config.AAConfig;
import com.ancientarcana.entity.SpectralWarrior;
import com.ancientarcana.item.armor.NecromancerArmorItem;
import com.ancientarcana.item.weapon.BloodletterItem;
import com.ancientarcana.item.weapon.WeaponAbilities;
import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.MagicStats;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModAttributes;
import com.ancientarcana.registry.ModEffects;
import com.ancientarcana.registry.ModEnchantments;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.Element;
import com.ancientarcana.spell.SpellContext;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

import static com.ancientarcana.gametest.AncientArcanaTests.*;
import static com.ancientarcana.gametest.TempleTests.rest;
import static com.ancientarcana.gametest.TempleTests.wield;

/** Necromancer Armor, the weapons of Darkness and their recipes. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DarkEquipmentTests {
    private static void wear(ServerPlayer player, ArmorItem.Type... types) {
        for (ArmorItem.Type type : ArmorItem.Type.values()) player.setItemSlot(type.getSlot(), ItemStack.EMPTY);
        for (ArmorItem.Type type : types) player.setItemSlot(type.getSlot(), new ItemStack(ModItems.NECROMANCER_ARMOR.get(type).get()));
        player.doTick();
    }

    private static float suffered(LivingEntity entity, DamageSource source) { return ForgeHooks.onLivingHurt(entity, source, 100); }

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type, double x, double z) {
        Mob mob = helper.spawnWithNoFreeWill(type, (float) x, 2, (float) z);
        mob.setOnGround(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.setHealth(50);
        return mob;
    }

    // ------------------------------------------------------------------ armor

    @GameTest(template = ARENA)
    public static void necromancerArmor(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED), regen = MagicStats.regenPerSecond(player, magic);
        int beam = MagicStats.cooldownTicks(player, spell("life_drain")), fire = MagicStats.cooldownTicks(player, spell("fireball"));
        wear(player, ArmorItem.Type.values());
        near(player.getAttributeValue(Attributes.ARMOR), 24, "armor");
        near(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS), 12, "toughness");
        near(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * 100, 40, "knockback resistance");
        near(player.getAttributeValue(Attributes.MOVEMENT_SPEED) / speed * 100, 105, "speed");
        for (ArmorItem.Type type : ArmorItem.Type.values()) {
            ItemStack ours = new ItemStack(ModItems.NECROMANCER_ARMOR.get(type).get()), elemental = new ItemStack(ModItems.ELEMENTAL_ARMOR.get(type).get());
            check(ours.getMaxDamage() == elemental.getMaxDamage() && ours.getEnchantmentValue() == elemental.getEnchantmentValue(), "Not the equal of the elemental " + type);
            check(ours.getItem().isValidRepairItem(ours, new ItemStack(ModItems.SOUL_CRYSTAL.get())), "Not repaired with crystal");
            for (Enchantment e : List.of(Enchantments.ALL_DAMAGE_PROTECTION, Enchantments.MENDING, ModEnchantments.MAX_MANA.get(), ModEnchantments.powerFor(Element.LIGHT).get())) check(e.canEnchant(ours), type + " refuses " + e.getDescriptionId());
        }
        near(MagicStats.maxMana(player, magic), 1050, "mana");
        for (String dark : List.of("life_drain", "soul_harvest")) near(MagicStats.powerMultiplier(player, spell(dark)) * 100, 115, dark);
        near(MagicStats.powerMultiplier(player, spell("fireball")) * 100, 100, "fire with the set");
        near(MagicStats.regenPerSecond(player, magic) * 100, (2 + 1050 * 0.005) * 1.2 * 100, "regeneration");
        check(MagicStats.cooldownTicks(player, spell("life_drain")) == Math.round(beam / 1.1), "Cooldown with the set: " + MagicStats.cooldownTicks(player, spell("life_drain")));
        check(MagicStats.cooldownTicks(player, spell("fireball")) == fire, "The set shortens other schools");

        Mob husk = mob(helper, EntityType.HUSK, 9.5, 12.5), boss = ModEntities.ANCIENT_LICH.get().create(helper.getLevel());
        for (Mob attacker : new Mob[]{husk, boss}) near(suffered(player, Targeting.damage(Element.DARKNESS, attacker, attacker)), 75, "darkness with the set");
        for (DamageSource source : List.of(player.damageSources().mobAttack(boss), player.damageSources().lava(), Targeting.damage(Element.FIRE, husk, husk), Targeting.damage(Element.LIGHT, husk, husk))) near(suffered(player, source), 100, source.getMsgId());
        wear(player, ArmorItem.Type.CHESTPLATE);
        near(suffered(player, Targeting.damage(Element.DARKNESS, husk, husk)), 90, "darkness with the chestplate");

        // Mixed sets: each piece keeps its own, neither set awakens.
        wear(player, ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS);
        player.setItemSlot(ArmorItem.Type.BOOTS.getSlot(), new ItemStack(ModItems.ELEMENTAL_ARMOR.get(ArmorItem.Type.BOOTS).get()));
        player.doTick();
        check(!NecromancerArmorItem.isFullSet(player), "A mixed set awakens");
        near(MagicStats.powerMultiplier(player, spell("life_drain")) * 100, 105, "mixed set");
        near(ModAttributes.darknessResistance(player) * 100, 20, "darkness resistance of a mixed set");
        near(ModAttributes.elementalResistance(player) * 100, 5, "elemental resistance of a mixed set");
        wear(player, ArmorItem.Type.BOOTS);
        near(ForgeHooks.onLivingFall(player, 23, 1)[1] * 100, 80, "fall with the boots");
        near(regen, 7, "regeneration without armor");
        finish(helper, player);
    }

    // ------------------------------------------------------------------ recipes

    private static ItemStack craft(GameTestHelper helper, List<ItemStack> items) {
        AbstractContainerMenu menu = new AbstractContainerMenu(null, 0) {
            @Override public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player p, int slot) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(net.minecraft.world.entity.player.Player p) { return true; }
        };
        NonNullList<ItemStack> grid = NonNullList.withSize(9, ItemStack.EMPTY);
        for (int i = 0; i < items.size(); i++) grid.set(i, items.get(i));
        var container = new TransientCraftingContainer(menu, 3, 3, grid);
        return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, container, helper.getLevel()).map(r -> r.assemble(container, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
    }

    @GameTest(template = ARENA)
    public static void darkRecipes(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        for (String id : List.of("soul_crystal", "necrotic_offering", "ancient_sarcophagus", "funerary_sarcophagus", "soul_rune", "soulreaper", "bloodletter", "gravetide", "staff_of_the_lich", "necromancer_helmet", "necromancer_chestplate", "necromancer_leggings", "necromancer_boots")) {
            var recipe = recipes.byKey(AncientArcana.id(id)).orElse(null);
            check(recipe != null, "No recipe for " + id);
            List<ItemStack> items = new java.util.ArrayList<>(recipe.getIngredients().stream().map(i -> i.getItems()[0].copy()).toList());
            java.util.Collections.reverse(items);
            ItemStack made = craft(helper, items);
            check(made.is(ForgeRegistries.ITEMS.getValue(AncientArcana.id(id))) && made.getCount() == 1, id + " gave " + made);
            items.remove(0);
            check(!craft(helper, items).is(made.getItem()), id + " without an ingredient");
            check(helper.getLevel().getServer().getAdvancements().getAdvancement(AncientArcana.id("recipes/" + id)) != null, "The recipe book never learns " + id);
        }
        ItemStack core = new ItemStack(ModItems.SOUL_CORE.get());
        check(recipes.getRecipes().stream().allMatch(r -> r.getId().getPath().equals("godslayer") || r.getIngredients().stream().noneMatch(i -> i.test(core))), "Something consumes the Soul Core");

        // The upgraded piece is still the same piece.
        ItemStack old = new ItemStack(Items.NETHERITE_CHESTPLATE);
        old.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 4);
        old.setHoverName(Component.literal("Dawn"));
        old.setRepairCost(7);
        old.setDamageValue(old.getMaxDamage() / 2);
        List<ItemStack> items = recipes.byKey(AncientArcana.id("necromancer_chestplate")).orElseThrow().getIngredients().stream().map(i -> i.test(new ItemStack(Items.NETHERITE_CHESTPLATE)) ? old : i.getItems()[0].copy()).toList();
        ItemStack made = craft(helper, items);
        check(EnchantmentHelper.getItemEnchantmentLevel(Enchantments.ALL_DAMAGE_PROTECTION, made) == 4 && made.getHoverName().getString().equals("Dawn") && made.getBaseRepairCost() == 7, "Lost in the upgrade: " + made.getTag());
        near((double) made.getDamageValue() / made.getMaxDamage() * 10, 5, "wear after the upgrade");
        check(old.getDamageValue() > 0 && old.is(Items.NETHERITE_CHESTPLATE), "The original changed");
        helper.succeed();
    }

    // ------------------------------------------------------------------ weapons

    @GameTest(template = ARENA)
    public static void soulreaperAndItsToll(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob near = mob(helper, EntityType.HUSK, 5.5, 12.5), beside = mob(helper, EntityType.HUSK, 5.5, 13.5), behind = mob(helper, EntityType.HUSK, 1.5, 12.5), villager = mob(helper, EntityType.VILLAGER, 5.5, 11.5), far = mob(helper, EntityType.HUSK, 13.5, 12.5);
        wield(player, ModItems.SOULREAPER.get());
        near(player.getAttributeValue(Attributes.ATTACK_DAMAGE), 14, "damage");
        near(player.getAttributeValue(Attributes.ATTACK_SPEED), 1, "speed");
        check(player.getMainHandItem().getMaxDamage() == 2500, "durability");
        near(player.getMaxHealth(), 14, "maximum health with it");
        player.doTick();
        check(player.getHealth() == 14, "More health than it can have: " + player.getHealth());
        // The other hand is of no use, nor gives a second toll.
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.SOULREAPER.get()));
        rest(player);
        near(player.getMaxHealth(), 14, "maximum health with two");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

        player.setHealth(2);
        magic.setMana(1000);
        check(WeaponAbilities.use(player), "No cleave");
        near(magic.mana(), 860, "mana");
        near(near.getHealth(), 26, "in front");
        near(beside.getHealth(), 26, "also in front");
        near(behind.getHealth(), 50, "behind");
        near(villager.getHealth(), 50, "a villager");
        near(far.getHealth(), 50, "too far");
        near(player.getHealth(), 10, "healed no more than eight");
        check(!WeaponAbilities.use(player), "No cooldown");
        near.invulnerableTime = 0;
        rest(player);
        player.setHealth(2);
        player.attack(near);
        near(player.getHealth(), 2 + 14 * 0.15, "after a charged blow");
        wield(player, Items.STICK);
        near(player.getMaxHealth(), 20, "maximum health without it");
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void bloodletterAsksForBlood(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob target = mob(helper, EntityType.HUSK, 5.5, 12.5), other = mob(helper, EntityType.HUSK, 7.5, 12.5);
        wield(player, ModItems.BLOODLETTER.get());
        near(player.getAttributeValue(Attributes.ATTACK_DAMAGE), 7, "damage");
        near(player.getAttributeValue(Attributes.ATTACK_SPEED), 2, "speed");
        magic.setMana(1000);
        player.setHealth(20);
        check(!WeaponAbilities.use(player) && magic.mana() == 1000 && player.getHealth() == 20, "A pact without a mark");
        player.attack(target);
        check(BloodletterItem.isMarked(player, target) && !BloodletterItem.isMarked(player, other), "Marks");
        target.setHealth(50);
        target.invulnerableTime = 0;
        double price = AAConfig.weaponValue("blood_pact_life");
        player.setHealth((float) price);
        check(!WeaponAbilities.use(player) && magic.mana() == 1000 && player.getHealth() == price, "It killed its owner");
        player.setHealth(20);
        check(WeaponAbilities.use(player), "No pact");
        near(player.getHealth(), 20 - price, "its owner");
        near(target.getHealth(), 50 - AAConfig.weaponValue("blood_pact_damage"), "the target");
        near(other.getHealth(), 50, "somebody else");
        check(!BloodletterItem.isMarked(player, target), "The mark is still there");
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void gravetideCommands(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob front = mob(helper, EntityType.HUSK, 6.5, 12.5), behind = mob(helper, EntityType.HUSK, 1.5, 12.5);
        wield(player, ModItems.GRAVETIDE.get());
        near(player.getAttributeValue(Attributes.ATTACK_DAMAGE), 10, "damage");
        near(player.getAttributeValue(Attributes.ATTACK_SPEED), 1.6, "speed");
        magic.setMana(1000);
        check(WeaponAbilities.use(player), "No command");
        near(front.getHealth(), 32, "in front");
        near(behind.getHealth(), 50, "behind");
        check(front.hasEffect(ModEffects.CURSE.get()) && !behind.hasEffect(ModEffects.CURSE.get()), "Curses");
        double cursed = blow(player, front), clean = blow(player, behind);
        // The curse itself already opens the wounds; the sword adds its own part.
        wield(player, Items.NETHERITE_SWORD);
        double byAnother = blow(player, front) / blow(player, behind);
        near(cursed / clean * 100, byAnother * 115, "charged blow on the cursed");
        finish(helper, player);
    }

    private static double blow(ServerPlayer player, Mob target) {
        target.setHealth(100);
        target.invulnerableTime = 0;
        rest(player);
        player.attack(target);
        return 100 - target.getHealth();
    }

    @GameTest(template = ARENA, timeoutTicks = 700)
    public static void theLegionOfTheStaff(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        ItemStack staff = new ItemStack(ModItems.LICH_STAFF.get()), glove = new ItemStack(ModItems.ANCIENT_SPELL_GLOVE.get());
        wield(player, ModItems.LICH_STAFF.get());
        near(player.getAttributeValue(Attributes.ATTACK_DAMAGE), 5, "damage");
        near(player.getAttributeValue(Attributes.ATTACK_SPEED), 1.2, "speed");
        Object[][] foci = {{ItemStack.EMPTY, ItemStack.EMPTY}, {glove, ItemStack.EMPTY}, {staff, ItemStack.EMPTY}, {staff, glove}};
        double[] dealt = new double[4];
        for (int i = 0; i < 4; i++) dealt[i] = focused(player, (ItemStack) foci[i][0], (ItemStack) foci[i][1]);
        check(dealt[1] > dealt[0], "The glove is no focus: " + dealt[0]);
        near(dealt[2], dealt[1] * 1.15, "with the staff");
        near(dealt[3], dealt[1] * 1.15, "with staff and glove");
        player.setItemInHand(InteractionHand.MAIN_HAND, staff);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

        Zombie enemy = helper.spawn(EntityType.ZOMBIE, 9, 2, 12);
        enemy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        enemy.setHealth(500);
        enemy.setTarget(player);
        magic.setMana(1000);
        check(WeaponAbilities.use(player), "No legion");
        near(magic.mana(), 780, "mana");
        java.util.function.Supplier<List<SpectralWarrior>> legion = () -> helper.getLevel().getEntitiesOfClass(SpectralWarrior.class, player.getBoundingBox().inflate(40), LivingEntity::isAlive);
        check(legion.get().size() == 3, "Warriors: " + legion.get());
        for (SpectralWarrior w : legion.get()) near(w.getMaxHealth(), 20, "health of a warrior");
        magic.setCooldown(AncientArcana.id("ability/grave_legion"), 0);
        check(!WeaponAbilities.use(player) && magic.mana() == 780, "Two legions at once");
        helper.runAfterDelay(200, () -> check(enemy.getHealth() < 480, "The legion does not fight: " + enemy.getHealth()));
        helper.runAfterDelay(520, () -> {
            check(legion.get().isEmpty(), "The legion does not leave: " + legion.get());
            finish(helper, player);
        });
    }

    /** Damage of a pulse of Life Drain with these in hand. */
    private static double focused(ServerPlayer player, ItemStack main, ItemStack off) {
        player.setItemInHand(InteractionHand.MAIN_HAND, main);
        player.setItemInHand(InteractionHand.OFF_HAND, off);
        return new SpellContext(spell("life_drain"), player, MagicCapability.get(player)).powered("damage_per_pulse");
    }
}
