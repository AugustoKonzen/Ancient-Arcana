package com.ancientarcana.gametest;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.FirstArcanist;
import com.ancientarcana.item.armor.ArcaneArmorItem.Tier;
import com.ancientarcana.magic.Targeting;
import com.ancientarcana.registry.ModEntities;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.spell.Element;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.Map;

import static com.ancientarcana.gametest.AncientArcanaTests.*;

/** How long the armors of the Arcane Beyond last. */
@GameTestHolder(AncientArcana.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArmorWearTests {
    private static final String ARENA = "gametest/arena";
    private static final ArmorItem.Type[] ALL = ArmorItem.Type.values();

    private ArmorWearTests() {}

    private static ItemStack piece(Tier tier, ArmorItem.Type type) { return new ItemStack(ModItems.ARCANE_ARMOR.get(tier).get(type).get()); }

    private static int[] wear(ServerPlayer player) { return Arrays.stream(ALL).mapToInt(t -> player.getItemBySlot(t.getSlot()).getDamageValue()).toArray(); }

    @GameTest(template = ARENA, batch = "armor_wear")
    public static void arcaneArmorsLast(GameTestHelper helper) {
        // Helmet, chestplate, leggings and boots; netherite has 407, 592, 555 and 481.
        Map<Tier, int[]> durability = Map.of(Tier.ARCANIUM, new int[]{2035, 2960, 2775, 2405}, Tier.AETHERIUM, new int[]{4884, 7104, 6660, 5772});
        durability.forEach((tier, all) -> {
            for (int i = 0; i < ALL.length; i++) check(piece(tier, ALL[i]).getMaxDamage() == all[i], tier + " " + ALL[i] + ": " + piece(tier, ALL[i]).getMaxDamage());
        });
        for (ArmorItem.Type type : ALL) check(!piece(Tier.TRANSCENDENT, type).isDamageableItem(), "Transcendent wears out");
        // The others are what they were: 1.2 times netherite.
        for (var set : java.util.List.of(ModItems.SERAPHIC_ARMOR, ModItems.NECROMANCER_ARMOR)) check(new ItemStack(set.get(ArmorItem.Type.HELMET).get()).getMaxDamage() == 488, "Another armor changed");

        // One from before, almost broken: it keeps the wear it had, and everything else.
        ItemStack old = piece(Tier.AETHERIUM, ArmorItem.Type.HELMET);
        old.enchant(Enchantments.UNBREAKING, 3);
        old.setHoverName(Component.literal("Survivor"));
        old.setDamageValue(700);
        ItemStack loaded = ItemStack.of(old.save(new net.minecraft.nbt.CompoundTag()));
        check(loaded.getDamageValue() == 700 && loaded.getMaxDamage() == 4884 && loaded.getHoverName().getString().equals("Survivor") && EnchantmentHelper.getItemEnchantmentLevel(Enchantments.UNBREAKING, loaded) == 3, "Changed by loading: " + loaded.getTag());

        ServerPlayer player = player(helper);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
        for (ArmorItem.Type type : ALL) player.setItemSlot(type.getSlot(), type == ArmorItem.Type.HELMET ? loaded.copy() : piece(Tier.AETHERIUM, type));
        for (int i = 0; i < 40; i++) player.doTick();
        check(player.getItemBySlot(ArmorItem.Type.HELMET.getSlot()).getDamageValue() == 700, "Repaired by wearing it");
        helper.runAfterDelay(65, () -> {
            for (ArmorItem.Type type : ALL) player.setItemSlot(type.getSlot(), piece(Tier.AETHERIUM, type));
            LivingEntity attacker = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK, new BlockPos(10, 2, 12));
            // Easy would halve the blow with the hand.
            helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
            // One blow wears once: a quarter of what reaches the armor, after 40% of Magic Resistance if it is magic.
            Object[][] blows = {{player.damageSources().mobAttack(attacker), 40f, 10}, {Targeting.damage(Element.ARCANE, attacker, attacker), 40f, 6}, {Targeting.damage(Element.LIGHT, attacker, attacker), 100f, 15}};
            for (Object[] blow : blows) {
                int[] before = wear(player);
                player.setHealth(1024);
                player.invulnerableTime = 0;
                check(player.hurt((net.minecraft.world.damagesource.DamageSource) blow[0], (float) blow[1]), "Not hurt");
                int[] after = wear(player);
                for (int i = 0; i < ALL.length; i++) check(after[i] - before[i] == (int) blow[2], "Wear of " + ALL[i] + " by " + blow[0] + ": " + (after[i] - before[i]) + " and not " + blow[2]);
            }
            finish(helper, player);
        });
    }

    /** Minutes of both phases against somebody who hardly moves and takes nearly everything: the worst case, not a fight. */
    @GameTest(template = ARENA, batch = "armor_wear_boss", timeoutTicks = 12000)
    public static void aetheriumOutlastsTheFirstArcanist(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        clean(helper);
        helper.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) if (x == 0 || z == 0 || x == 23 || z == 23) for (int y = 2; y < 7; y++) helper.setBlock(x, y, z, Blocks.BEDROCK);
        FirstArcanist[] boss = {null};
        double[] taken = {0};
        int[] blows = {0};
        helper.onEachTick(() -> {
            player.getFoodData().setFoodLevel(10);
            player.doTick();
            double lost = player.getMaxHealth() - player.getHealth();
            if (boss[0] != null) {
                taken[0] += lost;
                if (lost > 0) blows[0]++;
                boss[0].setTarget(player);
                boss[0].setHealth(Math.max(boss[0].getHealth(), boss[0].getMaxHealth() * 0.4f));
                if (helper.getTick() % 40 == 0) {
                    boss[0].invulnerableTime = 0;
                    boss[0].hurt(player.damageSources().playerAttack(player), 10);
                }
            }
            player.setHealth(player.getMaxHealth());
            Vec3 middle = helper.absoluteVec(new Vec3(8, 2, 12));
            if (player.position().subtract(middle).horizontalDistance() > 6.5 || player.getY() < middle.y - 1) player.teleportTo(middle.x, middle.y, middle.z);
        });
        Object[][] rounds = {{Tier.AETHERIUM, 3, false}, {Tier.AETHERIUM, 3, true}, {Tier.AETHERIUM, 0, false}, {Tier.AETHERIUM, 0, true}, {Tier.ARCANIUM, 3, false}, {Tier.ARCANIUM, 3, true}};
        var sequence = helper.startSequence().thenIdle(65);
        for (Object[] round : rounds) {
            Tier tier = (Tier) round[0];
            int unbreaking = (int) round[1];
            sequence.thenExecute(() -> {
                for (ArmorItem.Type type : ALL) {
                    ItemStack piece = piece(tier, type);
                    if (unbreaking > 0) piece.enchant(Enchantments.UNBREAKING, unbreaking);
                    player.setItemSlot(type.getSlot(), piece);
                }
                FirstArcanist mob = helper.spawn(ModEntities.FIRST_ARCANIST.get(), 14, 2, 12);
                if ((boolean) round[2]) {
                    mob.invulnerableTime = 0;
                    mob.hurt(mob.damageSources().magic(), mob.getMaxHealth() + 100);
                }
                taken[0] = blows[0] = 0;
                boss[0] = mob;
            }).thenIdle(1200).thenExecute(() -> {
                int[] wear = wear(player);
                int helmet = piece(tier, ArmorItem.Type.HELMET).getMaxDamage();
                LogUtils.getLogger().info("WEAR {} unbreaking {} phase {}: {} in a minute, {} blows, {} of damage; the helmet of {} lasts {} minutes", tier, unbreaking, (boolean) round[2] ? 2 : 1, wear, blows[0], Math.round(taken[0]), helmet, String.format("%.1f", (double) helmet / wear[0]));
                check(wear[0] > 0, "It does not wear out");
                // An old Aetherium helmet, with 733, would not have resisted three of these.
                check(helmet / wear[0] >= (tier == Tier.AETHERIUM && unbreaking > 0 ? 8 : 3), tier + " with Unbreaking " + unbreaking + " wears " + wear[0] + " a minute");
                boss[0] = null;
                clean(helper);
            }).thenIdle(20);
        }
        sequence.thenExecute(() -> {
            helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
            finish(helper, player);
        });
    }

    private static void clean(GameTestHelper helper) {
        helper.getLevel().getEntitiesOfClass(Entity.class, new AABB(helper.absolutePos(new BlockPos(12, 2, 12))).inflate(60), e -> !(e instanceof ServerPlayer)).forEach(Entity::discard);
    }
}
