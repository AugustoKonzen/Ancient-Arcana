package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.elemental.Affinity;
import com.ancientarcana.item.armor.ElementalArmorItem;
import com.ancientarcana.magic.MagicStats;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModAttributes;
import com.ancientarcana.registry.ModEnchantments;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.Element;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.ancientarcana.gametest.AncientArcanaTests.*;

/** The Elemental Armor: its pieces, the full set and Elemental Resistance. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArmorTests {
    private static ItemStack piece(ArmorItem.Type type) { return new ItemStack(ModItems.ELEMENTAL_ARMOR.get(type).get()); }

    private static void wear(ServerPlayer player, ArmorItem.Type... types) {
        for (ArmorItem.Type type : ArmorItem.Type.values()) player.setItemSlot(type.getSlot(), ItemStack.EMPTY);
        for (ArmorItem.Type type : types) player.setItemSlot(type.getSlot(), piece(type));
        player.doTick(); // attributes follow the equipment in the next tick
    }

    /** What is left of 100 points of damage before armor points count. */
    private static float suffered(LivingEntity entity, DamageSource source) { return ForgeHooks.onLivingHurt(entity, source, 100); }

    @GameTest(template = ARENA)
    public static void elementalArmorAttributes(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        wear(player, ArmorItem.Type.values());
        near(player.getAttributeValue(Attributes.ARMOR), 24, "armor");
        near(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS), 12, "toughness");
        near(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * 100, 40, "knockback resistance");
        near(player.getAttributeValue(Attributes.MOVEMENT_SPEED) / speed * 100, 105, "speed");
        Item[] netherite = {new Item(ArmorItem.Type.HELMET, new ItemStack(Items.NETHERITE_HELMET)), new Item(ArmorItem.Type.CHESTPLATE, new ItemStack(Items.NETHERITE_CHESTPLATE)),
                new Item(ArmorItem.Type.LEGGINGS, new ItemStack(Items.NETHERITE_LEGGINGS)), new Item(ArmorItem.Type.BOOTS, new ItemStack(Items.NETHERITE_BOOTS))};
        for (Item item : netherite) {
            check(Math.abs(piece(item.type).getMaxDamage() - item.stack.getMaxDamage() * 1.2) <= 0.5, "Durability of " + item.type);
        }

        for (ArmorItem.Type type : ArmorItem.Type.values()) {
            for (Enchantment e : List.of(Enchantments.ALL_DAMAGE_PROTECTION, Enchantments.UNBREAKING, Enchantments.MENDING, ModEnchantments.MANA_REGEN.get(), ModEnchantments.MAX_MANA.get(),
                    ModEnchantments.ELEMENTAL_POWER.get(), ModEnchantments.powerFor(Element.DARKNESS).get(), ModEnchantments.COOLDOWN_REDUCTION.get())) {
                check(e.canEnchant(piece(type)), type + " refuses " + e.getDescriptionId());
            }
        }
        wear(player);
        near(player.getAttributeValue(Attributes.MOVEMENT_SPEED) / speed * 100, 100, "speed without the boots");
        near(ModAttributes.elementalResistance(player) * 100, 0, "resistance without armor");
        finish(helper, player);
    }

    private record Item(ArmorItem.Type type, ItemStack stack) {}

    @GameTest(template = ARENA)
    public static void elementalResistanceFollowsTheDamageType(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(9, 2, 12)), boss = ModEntities.PRIMORDIAL.get().create(helper.getLevel());
        DamageSources vanilla = player.damageSources();

        wear(player, ArmorItem.Type.HELMET);
        near(suffered(player, Targeting.damage(Element.FIRE, husk, husk)), 95, "with the helmet");
        wear(player, ArmorItem.Type.CHESTPLATE);
        near(suffered(player, Targeting.damage(Element.FIRE, husk, husk)), 90, "with the chestplate");
        wear(player, ArmorItem.Type.values());
        for (Affinity a : Affinity.values()) {
            for (Mob attacker : new Mob[]{husk, boss}) near(suffered(player, Targeting.damage(a.element, attacker, attacker)), 75, a + " from " + attacker.getType());
        }
        for (DamageSource source : List.of(vanilla.onFire(), vanilla.inFire(), vanilla.lava(), vanilla.lightningBolt())) near(suffered(player, source), 75, source.getMsgId());
        for (DamageSource source : List.of(vanilla.mobAttack(husk), vanilla.mobAttack(boss), vanilla.fall(), vanilla.magic(),
                Targeting.damage(Element.DARKNESS, husk, husk), Targeting.damage(Element.LIGHT, husk, husk))) near(suffered(player, source), 100, source.getMsgId());

        // Nothing but the attribute matters, so any creature may have it, but none may be immune.
        husk.getAttribute(ModAttributes.ELEMENTAL_RESISTANCE.get()).setBaseValue(1.5);
        near(suffered(husk, Targeting.damage(Element.ICE, player, player)), 50, "a resistant husk");
        husk.getAttribute(ModAttributes.ELEMENTAL_RESISTANCE.get()).setBaseValue(5);
        check(suffered(husk, Targeting.damage(Element.ICE, player, player)) > 0, "Immune to an element");
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void elementalArmorMagic(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerMagic magic = master(player);
        double regen = MagicStats.regenPerSecond(player, magic);

        wear(player, ArmorItem.Type.HELMET);
        near(MagicStats.powerMultiplier(player, spell("fireball")) * 100, 105, "Arcane Focus");
        near(MagicStats.powerMultiplier(player, spell("curse")) * 100, 100, "Arcane Focus on darkness");

        wear(player, ArmorItem.Type.LEGGINGS);
        near(MagicStats.maxMana(player, magic), 1050, "Arcane Reservoir");
        magic.setProgression(0);
        check(!SpellEngine.meetsRequirements(magic, spell("fireball")), "Mana from equipment counts for learning");
        magic.setProgression(900);

        // Three pieces are not a set.
        wear(player, ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.BOOTS);
        check(!ElementalArmorItem.isFullSet(player), "Three pieces make a set");
        near(MagicStats.regenPerSecond(player, magic) * 100, regen * 100, "regeneration without the set");
        check(MagicStats.cooldownTicks(player, spell("earthquake")) == 240, "Cooldown without the set");

        wear(player, ArmorItem.Type.values());
        for (String name : List.of("wind_gust", "fireball", "frostbolt", "earthquake", "chain_lightning")) near(MagicStats.powerMultiplier(player, spell(name)) * 100, 115, name + " with the set");
        near(MagicStats.powerMultiplier(player, spell("healing_light")) * 100, 100, "light with the set");
        near(MagicStats.regenPerSecond(player, magic) * 100, (2 + 1050 * 0.005) * 1.2 * 100, "regeneration with the set");
        check(MagicStats.cooldownTicks(player, spell("earthquake")) == 218, "Cooldown with the set: " + MagicStats.cooldownTicks(player, spell("earthquake")));
        check(MagicStats.cooldownTicks(player, spell("healing_light")) == 100, "The set shortens other schools");

        // Enchantments add up with the bonuses of the armor.
        player.getItemBySlot(ArmorItem.Type.HELMET.getSlot()).enchant(ModEnchantments.powerFor(Element.FIRE).get(), 5);
        near(MagicStats.powerMultiplier(player, spell("fireball")) * 100, 215, "enchanted set");
        near(MagicStats.powerMultiplier(player, spell("frostbolt")) * 100, 115, "enchanted set, another element");
        finish(helper, player);
    }

    @GameTest(template = ARENA)
    public static void elementalBootsSoftenFalls(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        near(ForgeHooks.onLivingFall(player, 23, 1)[1] * 100, 100, "plain fall");
        wear(player, ArmorItem.Type.BOOTS);
        near(ForgeHooks.onLivingFall(player, 23, 1)[1] * 100, 80, "fall with the boots");
        finish(helper, player);
    }
}
