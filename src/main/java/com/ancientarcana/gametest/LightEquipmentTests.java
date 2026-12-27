package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.effect.CorruptionEffect;
import com.ancientarcana.item.armor.SeraphicArmorItem;
import com.ancientarcana.item.weapon.AegisOfDawnItem;
import com.ancientarcana.item.weapon.JudgementItem;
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
import net.minecraft.world.entity.animal.Wolf;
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

/** Weapons of Light, Seraphic Armor, their recipes and Corruption. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LightEquipmentTests {
    private static void wear(ServerPlayer player, ArmorItem.Type... types) {
        for (ArmorItem.Type type : ArmorItem.Type.values()) player.setItemSlot(type.getSlot(), ItemStack.EMPTY);
        for (ArmorItem.Type type : types) player.setItemSlot(type.getSlot(), new ItemStack(ModItems.SERAPHIC_ARMOR.get(type).get()));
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

    private static Wolf wolf(GameTestHelper helper, ServerPlayer owner, double x, double z) {
        Wolf wolf = (Wolf) mob(helper, EntityType.WOLF, x, z);
        wolf.tame(owner);
        wolf.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        wolf.setHealth(50);
        return wolf;
    }

    // ------------------------------------------------------------------ armor

    @GameTest(template = ARENA)
    public static void seraphicArmor(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED), regen = MagicStats.regenPerSecond(player, magic);
        int beam = MagicStats.cooldownTicks(player, spell("healing_light")), fire = MagicStats.cooldownTicks(player, spell("fireball"));
        wear(player, ArmorItem.Type.values());
        near(player.getAttributeValue(Attributes.ARMOR), 24, "armor");
        near(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS), 12, "toughness");
        near(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * 100, 40, "knockback resistance");
        near(player.getAttributeValue(Attributes.MOVEMENT_SPEED) / speed * 100, 105, "speed");
        for (ArmorItem.Type type : ArmorItem.Type.values()) {
            ItemStack ours = new ItemStack(ModItems.SERAPHIC_ARMOR.get(type).get()), elemental = new ItemStack(ModItems.ELEMENTAL_ARMOR.get(type).get());
            check(ours.getMaxDamage() == elemental.getMaxDamage() && ours.getEnchantmentValue() == elemental.getEnchantmentValue(), "Not the equal of the elemental " + type);
            check(ours.getItem().isValidRepairItem(ours, new ItemStack(ModItems.RADIANT_CRYSTAL.get())), "Not repaired with crystal");
            for (Enchantment e : List.of(Enchantments.ALL_DAMAGE_PROTECTION, Enchantments.MENDING, ModEnchantments.MAX_MANA.get(), ModEnchantments.powerFor(Element.LIGHT).get())) check(e.canEnchant(ours), type + " refuses " + e.getDescriptionId());
        }
        near(MagicStats.maxMana(player, magic), 1050, "mana");
        for (String light : List.of("healing_light", "radiant_beam", "divine_shield")) near(MagicStats.powerMultiplier(player, spell(light)) * 100, 115, light);
        near(MagicStats.powerMultiplier(player, spell("fireball")) * 100, 100, "fire with the set");
        near(MagicStats.regenPerSecond(player, magic) * 100, (2 + 1050 * 0.005) * 1.2 * 100, "regeneration");
        check(MagicStats.cooldownTicks(player, spell("healing_light")) == Math.round(beam / 1.1), "Cooldown with the set: " + MagicStats.cooldownTicks(player, spell("healing_light")));
        check(MagicStats.cooldownTicks(player, spell("fireball")) == fire, "The set shortens other schools");

        Mob husk = mob(helper, EntityType.HUSK, 9.5, 12.5), boss = ModEntities.FALLEN_ARCHANGEL.get().create(helper.getLevel());
        for (Mob attacker : new Mob[]{husk, boss}) near(suffered(player, Targeting.damage(Element.LIGHT, attacker, attacker)), 75, "light with the set");
        for (DamageSource source : List.of(player.damageSources().mobAttack(boss), player.damageSources().lava(), Targeting.damage(Element.FIRE, husk, husk), Targeting.damage(Element.DARKNESS, husk, husk))) near(suffered(player, source), 100, source.getMsgId());
        wear(player, ArmorItem.Type.CHESTPLATE);
        near(suffered(player, Targeting.damage(Element.LIGHT, husk, husk)), 90, "light with the chestplate");

        // Mixed sets: each piece keeps its own, neither set awakens.
        wear(player, ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS);
        player.setItemSlot(ArmorItem.Type.BOOTS.getSlot(), new ItemStack(ModItems.ELEMENTAL_ARMOR.get(ArmorItem.Type.BOOTS).get()));
        player.doTick();
        check(!SeraphicArmorItem.isFullSet(player), "A mixed set awakens");
        near(MagicStats.powerMultiplier(player, spell("healing_light")) * 100, 105, "mixed set");
        near(ModAttributes.lightResistance(player) * 100, 20, "light resistance of a mixed set");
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
    public static void lightRecipes(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        for (String id : List.of("radiant_crystal", "sacred_offering", "sunblade", "aegis_of_dawn", "judgement", "dawncaller", "seraphic_helmet", "seraphic_chestplate", "seraphic_leggings", "seraphic_boots")) {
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
        ItemStack core = new ItemStack(ModItems.RADIANT_CORE.get());
        check(recipes.getRecipes().stream().allMatch(r -> r.getId().getPath().equals("godslayer") || r.getIngredients().stream().noneMatch(i -> i.test(core))), "Something consumes the Radiant Core");

        // The upgraded piece is still the same piece.
        ItemStack old = new ItemStack(Items.NETHERITE_CHESTPLATE);
        old.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 4);
        old.setHoverName(Component.literal("Dawn"));
        old.setRepairCost(7);
        old.setDamageValue(old.getMaxDamage() / 2);
        List<ItemStack> items = recipes.byKey(AncientArcana.id("seraphic_chestplate")).orElseThrow().getIngredients().stream().map(i -> i.test(new ItemStack(Items.NETHERITE_CHESTPLATE)) ? old : i.getItems()[0].copy()).toList();
        ItemStack made = craft(helper, items);
        check(EnchantmentHelper.getItemEnchantmentLevel(Enchantments.ALL_DAMAGE_PROTECTION, made) == 4 && made.getHoverName().getString().equals("Dawn") && made.getBaseRepairCost() == 7, "Lost in the upgrade: " + made.getTag());
        near((double) made.getDamageValue() / made.getMaxDamage() * 10, 5, "wear after the upgrade");
        check(old.getDamageValue() > 0 && old.is(Items.NETHERITE_CHESTPLATE), "The original changed");
        helper.succeed();
    }

    // ------------------------------------------------------------------ weapons

    @GameTest(template = ARENA)
    public static void sunbladeAndItsNova(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob undead = mob(helper, EntityType.HUSK, 5.5, 12.5), living = mob(helper, EntityType.SPIDER, 5.5, 14.5), villager = mob(helper, EntityType.VILLAGER, 2.5, 13.5), far = mob(helper, EntityType.HUSK, 11.5, 12.5);
        Wolf wolf = wolf(helper, player, 2.5, 11.5);
        Mob undeadAlly = mob(helper, EntityType.SKELETON, 3.5, 15.5);
        var team = helper.getLevel().getScoreboard().addPlayerTeam("test" + player.getId());
        helper.getLevel().getScoreboard().addPlayerToTeam(player.getScoreboardName(), team);
        helper.getLevel().getScoreboard().addPlayerToTeam(undeadAlly.getScoreboardName(), team);
        wield(player, ModItems.SUNBLADE.get());
        near(player.getAttributeValue(Attributes.ATTACK_DAMAGE), 10, "damage");
        near(player.getAttributeValue(Attributes.ATTACK_SPEED), 1.6, "speed");
        check(player.getMainHandItem().getMaxDamage() == 2400, "durability");
        near(suffered(undead, player.damageSources().playerAttack(player)), 125, "blow on the undead");
        near(suffered(living, player.damageSources().playerAttack(player)), 100, "blow on the living");
        near(suffered(undead, Targeting.damage(Element.LIGHT, player, player)), 100, "magic with the sword in hand");

        player.setHealth(10);
        magic.setMana(1000);
        check(WeaponAbilities.use(player), "No nova");
        near(magic.mana(), 900, "mana");
        near(undead.getHealth(), 36, "undead after the nova");
        near(living.getHealth(), 36, "spider after the nova");
        near(player.getHealth(), 16, "the caster");
        near(wolf.getHealth(), 56, "the wolf");
        near(villager.getHealth(), 50, "a villager");
        near(undeadAlly.getHealth(), 50, "an undead ally");
        near(far.getHealth(), 50, "a distant enemy");
        check(!WeaponAbilities.use(player) && magic.mana() == 900, "No cooldown");
        // Another weapon in between does not help.
        wield(player, ModItems.DAWNCALLER.get());
        wield(player, ModItems.SUNBLADE.get());
        check(!WeaponAbilities.use(player), "Changing weapons resets the cooldown");
        helper.getLevel().getScoreboard().removePlayerTeam(team);
        finish(helper, player);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aegisStoresAndReleases(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob front = mob(helper, EntityType.HUSK, 7.5, 12.5), behind = mob(helper, EntityType.HUSK, 1.5, 12.5);
        ItemStack shield = new ItemStack(ModItems.AEGIS_OF_DAWN.get());
        check(shield.getMaxDamage() == 850, "durability");
        player.setItemInHand(InteractionHand.OFF_HAND, shield);
        magic.setMana(1000);
        check(!WeaponAbilities.use(player) && magic.mana() == 1000 && magic.cooldown(AncientArcana.id("ability/radiant_release")) == 0, "It released nothing at a price");
        helper.runAfterDelay(70, () -> { // new players cannot be hurt before
        player.startUsingItem(InteractionHand.OFF_HAND);
        for (int i = 0; i < 8; i++) player.doTick();
        check(player.isBlocking(), "Not blocking");
        float health = player.getHealth();
        player.hurt(player.damageSources().mobAttack(front), 46); // halved, plus one, on Easy
        near(player.getHealth(), health, "health behind the shield");
        near(AegisOfDawnItem.energy(shield), 6, "energy");
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().mobAttack(behind), 4);
        near(AegisOfDawnItem.energy(shield), 6, "energy from an unblocked blow");
        near(AegisOfDawnItem.energy(ItemStack.of(shield.save(new net.minecraft.nbt.CompoundTag()))), 6, "saved energy");
        for (int i = 0; i < 10; i++) AegisOfDawnItem.store(shield, 50);
        near(AegisOfDawnItem.energy(shield), 30, "the most it holds");
        behind.setHealth(50);
        magic.setMana(1000);
        check(WeaponAbilities.use(player), "No release");
        near(front.getHealth(), 20, "in front");
        near(behind.getHealth(), 50, "behind");
        near(magic.mana(), 940, "mana");
        near(AegisOfDawnItem.energy(shield), 0, "energy left");
        finish(helper, player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void judgementMarksAndCondemns(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob target = mob(helper, EntityType.HUSK, 5.5, 12.5), beside = mob(helper, EntityType.HUSK, 7.5, 12.5), away = mob(helper, EntityType.HUSK, 11.5, 12.5);
        wield(player, ModItems.JUDGEMENT.get());
        near(player.getAttributeValue(Attributes.ATTACK_DAMAGE), 16, "damage");
        near(player.getAttributeValue(Attributes.ATTACK_SPEED), 0.85, "speed");
        magic.setMana(1000);
        check(!WeaponAbilities.use(player) && magic.mana() == 1000, "A verdict without a mark");
        player.attack(target);
        check(JudgementItem.isMarked(player, target), "The blow left no mark");
        target.invulnerableTime = beside.invulnerableTime = 0;
        player.attack(beside);
        check(!JudgementItem.isMarked(player, beside), "A weak blow left a mark");
        // The other hand is of no use.
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        rest(player);
        player.gameMode.useItem(player, helper.getLevel(), player.getOffhandItem(), InteractionHand.OFF_HAND);
        check(!player.isBlocking() && !player.isUsingItem() && player.getOffhandItem().is(Items.SHIELD), "It can use a shield");
        for (Mob mob : List.of(target, beside, away)) {
            mob.setHealth(50);
            mob.invulnerableTime = 0;
            mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        }
        magic.setMana(1000);
        check(WeaponAbilities.use(player), "No verdict");
        near(magic.mana(), 850, "mana");
        check(!JudgementItem.isMarked(player, target), "The mark is still there");
        near(target.getHealth(), 50, "before the pillar");
        helper.runAfterDelay(25, () -> {
            near(target.getHealth(), 20, "under the pillar");
            near(beside.getHealth(), 20, "beside it");
            near(away.getHealth(), 50, "away from it");
            finish(helper, player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void dawncallerProtects(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Wolf wolf = wolf(helper, player, 5.5, 12.5);
        Mob enemy = mob(helper, EntityType.HUSK, 5.5, 14.5);
        wield(player, ModItems.DAWNCALLER.get());
        near(player.getAttributeValue(Attributes.ATTACK_DAMAGE), 5, "damage");
        near(player.getAttributeValue(Attributes.ATTACK_SPEED), 1.2, "speed");

        // A focus like the glove, not on top of it, and only its healing is better.
        near(MagicStats.powerMultiplier(player, spell("fireball")) * 100, 100, "fire with the staff");
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        player.setXRot(90);
        ItemStack staff = new ItemStack(ModItems.DAWNCALLER.get()), glove = new ItemStack(ModItems.ANCIENT_SPELL_GLOVE.get());
        near(healed(player, ItemStack.EMPTY, ItemStack.EMPTY), 8, "healing with nothing");
        double alone = healed(player, glove, ItemStack.EMPTY);
        check(alone > 8, "The glove is no focus");
        near(healed(player, staff, ItemStack.EMPTY), alone * 1.15, "healing with the staff");
        near(healed(player, staff, glove), alone * 1.15, "healing with staff and glove");
        player.setItemInHand(InteractionHand.MAIN_HAND, staff);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

        player.setHealth(50);
        magic.setMana(1000);
        check(WeaponAbilities.use(player), "No sanctuary");
        near(magic.mana(), 820, "mana");
        near(suffered(wolf, wolf.damageSources().generic()), 90, "an ally inside");
        near(suffered(enemy, enemy.damageSources().generic()), 100, "an enemy inside");
        // A second one in the same place adds nothing.
        magic.setCooldown(AncientArcana.id("ability/sanctuary"), 0);
        check(WeaponAbilities.use(player), "No second sanctuary");
        near(suffered(wolf, wolf.damageSources().generic()), 90, "inside two of them");
        helper.runAfterDelay(175, () -> {
            near(wolf.getHealth(), 58, "the wolf after eight seconds");
            near(enemy.getHealth(), 50, "the enemy after eight seconds");
            check(!wolf.hasEffect(ModEffects.SANCTUARY.get()), "It does not end");
            finish(helper, player);
        });
    }

    private static double healed(ServerPlayer player, ItemStack main, ItemStack off) {
        player.setItemInHand(InteractionHand.MAIN_HAND, main);
        player.setItemInHand(InteractionHand.OFF_HAND, off);
        player.setHealth(50);
        PlayerMagic magic = MagicCapability.get(player);
        magic.setMana(1000);
        magic.setCooldown(spell("healing_light"), 0);
        check(cast(player, "healing_light"), "Cannot cast with " + main);
        return player.getHealth() - 50;
    }

    // ------------------------------------------------------------------ corruption

    @GameTest(template = ARENA)
    public static void corruptionWeakensHealing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        master(player);
        Mob source = mob(helper, EntityType.HUSK, 9.5, 12.5);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        for (int hits = 1; hits <= 7; hits++) {
            CorruptionEffect.add(player, source);
            player.setHealth(10);
            player.heal(10);
            near(player.getHealth(), 20 - 0.8 * Math.min(5, hits), "healing after " + hits + " hits");
            check(player.getEffect(ModEffects.CORRUPTION.get()).getDuration() == CorruptionEffect.DURATION, "The duration is not renewed");
        }
        near(player.getMaxHealth(), 100, "maximum health");
        MagicCapability.get(player).setMana(1000);
        player.setXRot(90);
        check(cast(player, "purification") && !player.hasEffect(ModEffects.CORRUPTION.get()), "Purification does not remove it");
        CorruptionEffect.add(player, source);
        player.curePotionEffects(new ItemStack(Items.MILK_BUCKET));
        check(!player.hasEffect(ModEffects.CORRUPTION.get()), "Milk does not remove it");
        finish(helper, player);
    }
}
