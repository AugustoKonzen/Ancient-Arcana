package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.item.armor.ArcaneArmorItem.Tier;
import com.ancientarcana.item.weapon.WeaponAbilities;
import com.ancientarcana.magic.CastingFocus;
import com.ancientarcana.magic.MagicStats;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SupremeCasting;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModAttributes;
import com.ancientarcana.registry.ModEnchantments;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.Element;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static com.ancientarcana.gametest.AncientArcanaTests.*;
import static com.ancientarcana.gametest.TempleTests.chance;
import static com.ancientarcana.gametest.TempleTests.rest;
import static com.ancientarcana.gametest.TempleTests.wield;

/** Arcanium, Aetherium and Transcendent Armor, the three arcane swords, their recipes and the loot of the citadel. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EndgameTests {
    private static final String ARENA = "gametest/arena";
    private static final ArmorItem.Type[] ALL = ArmorItem.Type.values();

    private EndgameTests() {}

    private static void wear(ServerPlayer player, Tier tier, ArmorItem.Type... types) {
        for (ArmorItem.Type type : ALL) player.setItemSlot(type.getSlot(), ItemStack.EMPTY);
        for (ArmorItem.Type type : types) player.setItemSlot(type.getSlot(), new ItemStack(ModItems.ARCANE_ARMOR.get(tier).get(type).get()));
        player.doTick();
    }

    private static float suffered(LivingEntity entity, DamageSource source) { return ForgeHooks.onLivingHurt(entity, source, 100); }

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type, double x, double z) {
        Mob mob = helper.spawnWithNoFreeWill(type, (float) x, 2, (float) z);
        mob.setOnGround(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.setHealth(1024);
        return mob;
    }

    private static double lost(LivingEntity mob) { return mob.getMaxHealth() - mob.getHealth(); }

    // ------------------------------------------------------------------ armor

    @GameTest(template = ARENA)
    public static void arcaneArmors(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob husk = mob(helper, EntityType.HUSK, 9.5, 12.5);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        int fire = MagicStats.cooldownTicks(player, spell("fireball"));
        // armor, toughness, knockback, magic, mana, speed, fall, power, regeneration, cooldown
        Map<Tier, double[]> sets = Map.of(Tier.ARCANIUM, new double[]{26, 14, 50, 25, 75, 105, 75, 115, 1.2, 10}, Tier.AETHERIUM, new double[]{28, 16, 60, 40, 150, 110, 60, 120, 1.35, 15}, Tier.TRANSCENDENT, new double[]{30, 20, 90, 60, 1000, 115, 25, 200, 3, 50});
        sets.forEach((tier, set) -> {
            wear(player, tier, ALL);
            String of = " with " + tier;
            near(player.getAttributeValue(Attributes.ARMOR), set[0], "armor" + of);
            near(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS), set[1], "toughness" + of);
            near(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * 100, set[2], "knockback resistance" + of);
            near(ModAttributes.magicResistance(player) * 100, set[3], "magic resistance" + of);
            double most = MagicStats.maxMana(player, magic);
            near(most, 1000 + set[4], "mana" + of);
            near(player.getAttributeValue(Attributes.MOVEMENT_SPEED) / speed * 100, set[5], "speed" + of);
            near(ForgeHooks.onLivingFall(player, 23, 1)[1] * 100, set[6], "fall" + of);
            for (String each : List.of("fireball", "healing_light", "life_drain")) near(MagicStats.powerMultiplier(player, spell(each)) * 100, set[7], each + of);
            near(MagicStats.regenPerSecond(player, magic) * 10, (2 + most * 0.005) * set[8] * 10, "regeneration" + of);
            int cooldown = MagicStats.cooldownTicks(player, spell("fireball"));
            LogUtils.getLogger().info("ENDGAME cooldown of 100%{}: {} of {}", of, cooldown, fire);
            check(cooldown >= 1 && cooldown < fire, "cooldown" + of + ": " + cooldown + " of " + fire);
            double general = tier == Tier.TRANSCENDENT ? 0.1 : 1;
            for (Element element : Element.values()) near(suffered(player, Targeting.damage(element, husk, husk)), 100 * general * (element == Element.CHAOS ? 1 : 1 - set[3] / 100), element + of);
            near(suffered(player, player.damageSources().lava()), 100 * general * (1 - set[3] / 100), "lava, which counts as fire," + of);
            for (DamageSource plain : List.of(player.damageSources().mobAttack(husk), player.damageSources().fall(), player.damageSources().explosion(husk, husk))) near(suffered(player, plain), 100 * general, plain.getMsgId() + of);
            for (DamageSource absolute : List.of(player.damageSources().fellOutOfWorld(), player.damageSources().genericKill())) near(suffered(player, absolute), 100, absolute.getMsgId() + of);
            for (ArmorItem.Type type : ALL) {
                ItemStack piece = player.getItemBySlot(type.getSlot());
                check(piece.isDamageableItem() == (tier != Tier.TRANSCENDENT) && piece.isEnchantable(), type + " wears out wrongly" + of);
                for (Enchantment e : List.of(Enchantments.ALL_DAMAGE_PROTECTION, ModEnchantments.MAX_MANA.get())) check(e.canEnchant(piece), type + " refuses " + e.getDescriptionId() + of);
            }
        });
        // Mixed: everybody keeps its own, and no set awakens.
        wear(player, Tier.AETHERIUM, ALL);
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.ARCANE_ARMOR.get(Tier.ARCANIUM).get(ArmorItem.Type.BOOTS).get()));
        player.doTick();
        near(ModAttributes.magicResistance(player) * 100, 27.5, "magic resistance of a mixed set");
        near(MagicStats.powerMultiplier(player, spell("fireball")) * 100, 108, "power of a mixed set");
        check(MagicStats.cooldownTicks(player, spell("fireball")) == fire, "A mixed set shortens cooldowns");
        wear(player, Tier.TRANSCENDENT, ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS);
        near(suffered(player, player.damageSources().mobAttack(husk)), 62.5, "blow with three supreme pieces");
        near(suffered(player, Targeting.damage(Element.FIRE, husk, husk)), 62.5 * 0.55, "fire with three supreme pieces");
        check(!player.getAbilities().mayfly, "Three pieces fly");
        // The armor of a school adds to it, for its own school only.
        wear(player, Tier.AETHERIUM);
        near(player.getAttributeValue(Attributes.ARMOR), 0, "armor without armor");
        near(suffered(player, Targeting.damage(Element.ARCANE, husk, husk)), 100, "nothing left behind");
        near(MagicStats.maxMana(player, magic), 1000, "mana without armor");
        finish(helper, player);
    }

    @GameTest(template = ARENA, batch = "ascendant", timeoutTicks = 900)
    public static void ascendant(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        helper.onEachTick(player::doTick);
        helper.startSequence().thenIdle(65).thenExecute(() -> {
            wear(player, Tier.TRANSCENDENT, ALL);
            near(player.getMaxHealth(), 100, "maximum health");
            near(player.getHealth(), 20, "wearing it heals");
            check(magic.mana() < 1010, "wearing it fills the mana: " + magic.mana());
            check(player.getAbilities().mayfly && !player.isCreative() && !player.getAbilities().instabuild, "No flight");
            check(magic.ward() <= 4, "The ward begins full: " + magic.ward());
            player.getFoodData().setFoodLevel(10);
            player.getFoodData().setSaturation(0);
        }).thenIdle(100).thenExecute(() -> {
            check(player.getHealth() >= 36 && player.getHealth() <= 44, "Healed to " + player.getHealth() + " in five seconds");
            check(magic.ward() >= 12 && magic.ward() <= 28, "Ward after five seconds: " + magic.ward());
        }).thenIdle(200).thenExecute(() -> {
            near(magic.ward(), 40, "the full ward");
            // Golden hearts of others go first and are not touched by it.
            player.setAbsorptionAmount(5);
            float health = player.getHealth();
            player.invulnerableTime = 0;
            player.hurt(player.damageSources().magic(), 200);
            near(player.getAbsorptionAmount(), 0, "golden hearts");
            near(magic.ward(), 40 - (200 * 0.1 - 5), "ward after 20");
            near(player.getHealth(), health, "health behind the ward");
        }).thenIdle(60).thenExecute(() -> {
            near(magic.ward(), 25, "the ward does not wait");
            // Off and on again
            wear(player, Tier.TRANSCENDENT);
            near(magic.ward(), 0, "ward without the armor");
            near(player.getHealth(), 20, "health without the armor");
            check(!player.getAbilities().mayfly && !player.getAbilities().flying, "It still flies");
            wear(player, Tier.TRANSCENDENT, ALL);
            check(magic.ward() <= 4 && player.getHealth() <= 24, "Taking it off and on fills something: " + magic.ward() + ", " + player.getHealth());
            // Who could fly already goes on.
            wear(player, Tier.TRANSCENDENT);
            player.getAbilities().mayfly = true;
            wear(player, Tier.TRANSCENDENT, ALL);
            wear(player, Tier.TRANSCENDENT);
            check(player.getAbilities().mayfly, "It took a flight that was not its own");
            player.getAbilities().mayfly = false;
            wear(player, Tier.TRANSCENDENT, ALL);
            player.setGameMode(GameType.CREATIVE);
            player.doTick();
            wear(player, Tier.TRANSCENDENT);
            check(player.getAbilities().mayfly, "Creative players fall");
            player.setGameMode(GameType.SURVIVAL);
            player.doTick();
            check(!player.getAbilities().mayfly, "Flight is left from Creative");
            // The void does not care, and neither does /kill.
            wear(player, Tier.TRANSCENDENT, ALL);
            player.kill();
            check(player.isDeadOrDying(), "It is immortal");
            clear(helper);
            player.discard();
        }).thenSucceed();
    }

    private static void clear(GameTestHelper helper) { helper.getLevel().getEntitiesOfClass(Entity.class, new AABB(helper.absolutePos(new BlockPos(12, 2, 12))).inflate(50), e -> !(e instanceof ServerPlayer)).forEach(Entity::discard); }

    // ------------------------------------------------------------------ swords

    @GameTest(template = ARENA, batch = "arcane_blades")
    public static void arcaneBlades(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob near = mob(helper, EntityType.HUSK, 8.5, 12.5), beside = mob(helper, EntityType.HUSK, 8.5, 14.3), far = mob(helper, EntityType.HUSK, 16.5, 12.5), hidden = mob(helper, EntityType.HUSK, 20.5, 12.5);
        Object[][] blades = {{ModItems.ARCANIUM_BLADE.get(), 13, 1.6, 2900, 110, 130, 28, 200}, {ModItems.AETHERIUM_BLADE.get(), 20, 1.4, 3800, 115, 200, 45, 280}};
        for (Object[] blade : blades) {
            Item item = (Item) blade[0];
            boolean second = item == ModItems.AETHERIUM_BLADE.get();
            wield(player, item);
            near(player.getAttributeValue(Attributes.ATTACK_DAMAGE), (int) blade[1], "damage of " + item);
            near(player.getAttributeValue(Attributes.ATTACK_SPEED), (double) blade[2], "speed of " + item);
            check(player.getMainHandItem().getMaxDamage() == (int) blade[3], "durability of " + item);
            near(CastingFocus.staffPower(player, spell("fireball")) * 100, (int) blade[4] - 100, "power with " + item);
            for (int y = 2; y < 6; y++) for (int z = 9; z < 17; z++) helper.setBlock(18, y, z, Blocks.STONE);
            for (Mob each : List.of(near, beside, far, hidden)) {
                each.setHealth(1024);
                each.invulnerableTime = 0;
            }
            magic.setMana(1000);
            check(WeaponAbilities.use(player), "No ability of " + item);
            near(magic.mana(), 1000 - (int) blade[5], "mana after " + item);
            near(lost(near), (int) blade[6], "in front of " + item);
            near(lost(beside), second ? 45 : 0, "beside " + item);
            near(lost(far), second ? 45 : 0, "far from " + item);
            near(lost(hidden), 0, "behind a wall from " + item);
            check(!WeaponAbilities.use(player), "No cooldown of " + item);
            check(player.getMainHandItem().isEnchantable() && Enchantments.SHARPNESS.canEnchant(player.getMainHandItem()), item + " cannot be enchanted");
        }
        // Not together with the glove
        wield(player, ModItems.AETHERIUM_BLADE.get());
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.GODSLAYER.get()));
        near(CastingFocus.staffPower(player, spell("fireball")) * 100, 15, "power with another sword in the other hand");
        check(!CastingFocus.hasGlove(player), "The glove counts too");
        clear(helper);
        finish(helper, player);
    }

    @GameTest(template = ARENA, batch = "godslayer", timeoutTicks = 1200)
    public static void godslayer(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        Mob near = mob(helper, EntityType.HUSK, 8.5, 12.5), wide = mob(helper, EntityType.HUSK, 14.5, 16.5), aside = mob(helper, EntityType.HUSK, 14.5, 20.5), behind = mob(helper, EntityType.HUSK, 1.5, 12.5);
        Vec3 home = player.position();
        Runnable heal = () -> List.of(near, wide, aside, behind).forEach(m -> {
            m.setHealth(1024);
            m.invulnerableTime = 0;
        });
        helper.onEachTick(player::doTick);
        helper.startSequence().thenIdle(65).thenExecute(() -> {
            wield(player, ModItems.GODSLAYER.get());
            ItemStack sword = player.getMainHandItem();
            near(player.getAttributeValue(Attributes.ATTACK_DAMAGE), 50, "damage");
            near(player.getAttributeValue(Attributes.ATTACK_SPEED), 1.4, "speed");
            near(CastingFocus.staffPower(player, spell("fireball")) * 100, 25, "power");
            check(!sword.isDamageableItem() && sword.isEnchantable() && Enchantments.SHARPNESS.canEnchant(sword), "It wears out, or cannot be enchanted");
            // Half of what the armor would have stopped
            near.getAttribute(Attributes.ARMOR).setBaseValue(20);
            float plain = CombatRules.getDamageAfterAbsorb(50, 20, 0);
            rest(player);
            player.attack(near);
            near(lost(near), 50 - (50 - plain) / 2, "a charged blow on armor");
            near(near.getAttributeValue(Attributes.ARMOR), 20, "the armor of the victim changed");
            near.setHealth(1024);
            near.invulnerableTime = 0;
            player.attack(near);
            check(lost(near) < 20, "A hurried blow pierces armor too: " + lost(near));
            near.getAttribute(Attributes.ARMOR).setBaseValue(0);
            heal.run();
            player.teleportTo(home.x, home.y, home.z);
            // Neither armor nor enchantments touch it.
            wear(player, Tier.TRANSCENDENT, ALL);
            magic.setMana(999);
            check(!WeaponAbilities.use(player) && !SupremeCasting.isPreparing(player), "Not enough mana");
            magic.setMana(1500);
            check(WeaponAbilities.use(player) && SupremeCasting.isPreparing(player), "No Annihilation");
            check(magic.mana() == 1500, "Paid too soon");
        }).thenIdle(40).thenExecute(() -> check(lost(near) == 0 && SupremeCasting.isPreparing(player), "Not three seconds")).thenIdle(40).thenExecute(() -> {
            check(!SupremeCasting.isPreparing(player), "It does not end");
            near(lost(near), 300, "Annihilation in front");
            near(lost(wide), 300, "Annihilation at the edge");
            near(lost(aside), 0, "Annihilation aside");
            near(lost(behind), 0, "Annihilation behind");
            check(magic.mana() >= 500 && magic.mana() < 700, "Mana left: " + magic.mana());
            int left = magic.cooldown(SupremeCasting.Art.ANNIHILATION.id());
            check(left > 1100 && left <= 1200, "Cooldown of Annihilation: " + left);
            check(magic.cooldown(SupremeCasting.Art.JUDGEMENT.id()) > 0, "Both one after the other");
            heal.run();
        }).thenIdle(100).thenExecute(() -> {
            magic.setMana(1800);
            player.setShiftKeyDown(true);
            check(WeaponAbilities.use(player) && SupremeCasting.isPreparing(player), "No Judgement");
        }).thenIdle(30).thenExecute(() -> {
            // Another sword in the hand, and nothing happened.
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.GODSLAYER.get()));
        }).thenIdle(3).thenExecute(() -> {
            check(!SupremeCasting.isPreparing(player) && magic.mana() >= 1800, "Not cancelled, or paid: " + magic.mana());
            int left = magic.cooldown(SupremeCasting.Art.JUDGEMENT.id());
            check(left > 0 && left <= 20, "Cooldown after giving up: " + left);
            check(magic.cooldown(SupremeCasting.Art.ANNIHILATION.id()) > 900, "A new sword is ready");
        }).thenIdle(25).thenExecute(() -> {
            check(WeaponAbilities.use(player), "No Judgement again");
            player.teleportTo(home.x + 2.5, home.y, home.z);
        }).thenIdle(3).thenExecute(() -> check(!SupremeCasting.isPreparing(player), "It can be done walking")).thenIdle(25).thenExecute(() -> {
            player.teleportTo(home.x, home.y, home.z);
            for (int y = 2; y < 6; y++) for (int z = 18; z < 23; z++) for (int x = 12; x < 14; x++) helper.setBlock(x, y, z, Blocks.STONE);
            check(WeaponAbilities.use(player), "No Judgement at last");
        }).thenIdle(105).thenExecute(() -> {
            near(lost(near), 999, "Judgement");
            near(lost(wide), 999, "Judgement farther");
            near(lost(behind), 999, "Judgement behind");
            near(lost(aside), 0, "Judgement behind a wall");
            check(magic.mana() < 150, "Mana left: " + magic.mana());
            int left = magic.cooldown(SupremeCasting.Art.JUDGEMENT.id());
            check(left > 5900 && left <= 6000, "Cooldown of Judgement: " + left);
            check(player.getEffect(MobEffects.WEAKNESS).getAmplifier() == 3 && player.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == 1, "No fatigue");
            PlayerMagic copy = new PlayerMagic();
            copy.load(magic.save());
            check(copy.cooldown(SupremeCasting.Art.JUDGEMENT.id()) == left, "The cooldown is not saved");
            clear(helper);
            player.discard();
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ recipes

    private static ItemStack craft(GameTestHelper helper, List<ItemStack> items) {
        AbstractContainerMenu menu = new AbstractContainerMenu(null, 0) {
            @Override public ItemStack quickMoveStack(Player p, int slot) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(Player p) { return true; }
        };
        NonNullList<ItemStack> grid = NonNullList.withSize(9, ItemStack.EMPTY);
        for (int i = 0; i < items.size(); i++) grid.set(i, items.get(i));
        var container = new TransientCraftingContainer(menu, 3, 3, grid);
        return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, container, helper.getLevel()).map(r -> r.assemble(container, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
    }

    private static List<ItemStack> ingredients(GameTestHelper helper, String id, ItemStack instead) {
        return helper.getLevel().getRecipeManager().byKey(AncientArcana.id(id)).orElseThrow(() -> new IllegalStateException("No recipe for " + id)).getIngredients().stream().map(i -> i.test(instead) ? instead : i.getItems()[0].copy()).toList();
    }

    @GameTest(template = ARENA)
    public static void endgameRecipes(GameTestHelper helper) {
        List<String> ids = new ArrayList<>(List.of("convergent_alloy", "arcanist_offering", "throne_of_convergence", "transcendent_matrix", "arcanium_blade", "aetherium_blade", "godslayer"));
        for (Tier tier : Tier.values()) for (ArmorItem.Type type : ALL) ids.add(tier.id() + "_" + type.getName());
        for (String id : ids) {
            List<ItemStack> items = new ArrayList<>(ingredients(helper, id, ItemStack.EMPTY));
            Collections.reverse(items);
            check(items.size() <= 9, id + " needs " + items.size() + " slots");
            ItemStack made = craft(helper, items);
            check(made.is(ForgeRegistries.ITEMS.getValue(AncientArcana.id(id))) && made.getCount() == 1, id + " gave " + made);
            items.remove(0);
            check(!craft(helper, items).is(made.getItem()), id + " without an ingredient");
            check(helper.getLevel().getServer().getAdvancements().getAdvancement(AncientArcana.id("recipes/" + id)) != null, "The recipe book never learns " + id);
        }
        // Nothing that prepares for the boss needs what only the boss has.
        for (Item prize : List.of(ModItems.HEART_OF_THE_FIRST_ARCANIST.get(), ModItems.TRANSCENDENT_MATRIX.get())) for (Recipe<?> recipe : helper.getLevel().getRecipeManager().getRecipes())
            if (recipe.getIngredients().stream().anyMatch(i -> i.test(new ItemStack(prize)))) {
                String path = recipe.getId().getPath();
                check(prize == ModItems.TRANSCENDENT_MATRIX.get() ? path.startsWith("transcendent_") || path.equals("godslayer") : path.equals("transcendent_matrix"), path + " needs " + prize);
            }
        // Upgrades keep the piece; the supreme ones only what is worth keeping of the main one.
        ItemStack old = new ItemStack(Items.NETHERITE_SWORD);
        old.enchant(Enchantments.SHARPNESS, 5);
        old.setHoverName(Component.literal("Dawn"));
        old.setDamageValue(old.getMaxDamage() / 2);
        ItemStack arcanium = craft(helper, ingredients(helper, "arcanium_blade", old)), aetherium = craft(helper, ingredients(helper, "aetherium_blade", arcanium));
        near((double) aetherium.getDamageValue() / aetherium.getMaxDamage() * 10, 5, "wear after two upgrades");
        aetherium.getOrCreateTag().putInt("Something", 1);
        ItemStack supreme = craft(helper, ingredients(helper, "godslayer", aetherium));
        check(EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SHARPNESS, supreme) == 5 && supreme.getHoverName().getString().equals("Dawn"), "Lost in the upgrade: " + supreme.getTag());
        check(!supreme.getTag().contains("Something") && !supreme.getTag().contains("Damage"), "Copied too much: " + supreme.getTag());
        ItemStack school = new ItemStack(ModItems.SERAPHIC_ARMOR.get(ArmorItem.Type.HELMET).get()), base = new ItemStack(ModItems.ARCANE_ARMOR.get(Tier.AETHERIUM).get(ArmorItem.Type.HELMET).get());
        school.enchant(Enchantments.FIRE_PROTECTION, 4);
        base.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 4);
        List<ItemStack> items = ingredients(helper, "transcendent_helmet", base).stream().map(i -> i.is(school.getItem()) ? school : i).toList();
        ItemStack helmet = craft(helper, items);
        check(EnchantmentHelper.getEnchantments(helmet).equals(Map.of(Enchantments.ALL_DAMAGE_PROTECTION, 4)), "Enchantments: " + EnchantmentHelper.getEnchantments(helmet));
        helper.succeed();
    }

    // ------------------------------------------------------------------ loot

    @GameTest(template = ARENA)
    public static void citadelLoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        String boss = "entities/the_first_arcanist";
        chance(level, boss, ModItems.HEART_OF_THE_FIRST_ARCANIST.get(), 1, 1, 1);
        chance(level, boss, ModItems.ARCANE_ESSENCE.get(), 1, 20, 32);
        chance(level, boss, ModItems.CITADEL_FRAGMENT.get(), 1, 8, 12);
        chance(level, boss, ModItems.RIFT_CRYSTAL.get(), 1, 6, 10);
        chance(level, boss, ModItems.AETHERIUM_INGOT.get(), 1, 4, 8);
        chance(level, boss, ModItems.CONVERGENT_ALLOY.get(), 1, 2, 4);
        List<String> tables = new ArrayList<>(List.of(boss));
        for (String part : List.of("hall", "bastion", "archives", "foundry", "causeway", "treasure")) tables.add("chests/arcane_citadel/" + part);
        for (String mob : List.of("rift_wraith", "astral_sentinel", "convergence_mage", "arcane_colossus")) tables.add("entities/" + mob);
        Item[] prizes = {ModItems.HEART_OF_THE_FIRST_ARCANIST.get(), ModItems.TRANSCENDENT_MATRIX.get(), ModItems.GODSLAYER.get(), ModItems.ARCANE_ARMOR.get(Tier.TRANSCENDENT).get(ArmorItem.Type.HELMET).get()};
        for (String table : tables) {
            check(level.getServer().getLootData().getLootTable(AncientArcana.id(table)) != LootTable.EMPTY, "No table " + table);
            for (Item prize : prizes) if (!table.equals(boss) || prize != prizes[0]) chance(level, table, prize, 0, 0, 0);
        }
        helper.succeed();
    }
}
