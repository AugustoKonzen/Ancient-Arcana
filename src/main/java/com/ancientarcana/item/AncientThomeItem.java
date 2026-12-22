package com.ancientarcana.item;

import com.ancientarcana.magic.MagicCapability;
import com.ancientarcana.magic.PlayerMagic;
import com.ancientarcana.magic.SpellEngine;
import com.ancientarcana.magic.SpellFx;
import com.ancientarcana.registry.ModItems;
import com.ancientarcana.registry.ModParticles;
import com.ancientarcana.spell.School;
import com.ancientarcana.spell.Spell;
import com.ancientarcana.spell.Spells;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Scroll that teaches the unorthodox spell written on it; the only way to learn one. */
public final class AncientThomeItem extends Item {
    private static final String SPELL = "Spell";

    public AncientThomeItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(Spell spell) {
        ItemStack stack = new ItemStack(ModItems.ANCIENT_UNORTHODOX_THOME.get());
        stack.getOrCreateTag().putString(SPELL, spell.id().toString());
        return stack;
    }

    @Nullable
    public static Spell spell(ItemStack stack) {
        if (!stack.hasTag()) return null;
        Spell spell = Spells.get(ResourceLocation.tryParse(stack.getTag().getString(SPELL)));
        return spell != null && spell.school() == School.UNORTHODOX ? spell : null;
    }

    /** Colour of the seal (layer 1), different for each spell. */
    public static int color(ItemStack stack, int layer) {
        Spell spell = spell(stack);
        if (layer != 1 || spell == null) return 0xFFFFFF;
        List<Spell> all = Spells.ofSchool(School.UNORTHODOX);
        return Mth.hsvToRgb((float) all.indexOf(spell) / all.size(), 0.65f, 1);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Spell spell = spell(stack);
        if (spell == null) return InteractionResultHolder.pass(stack);
        if (!(player instanceof ServerPlayer reader)) return InteractionResultHolder.success(stack);

        PlayerMagic magic = MagicCapability.get(reader);
        boolean first = Spells.ofSchool(School.UNORTHODOX).stream().noneMatch(magic::knows);
        if (!SpellEngine.learnUnorthodox(reader, spell)) {
            SpellEngine.fail(reader, Component.translatable("message.ancientarcana.thome.known"));
            return InteractionResultHolder.fail(stack);
        }
        if (!reader.getAbilities().instabuild) stack.shrink(1);
        reader.displayClientMessage(Component.translatable("message.ancientarcana.thome.learned", spell.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        if (first) reader.sendSystemMessage(Component.translatable("message.ancientarcana.thome.revealed").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        SpellFx.around(reader.serverLevel(), ModParticles.GLYPH.get(), reader, 40, 0.05);
        SpellFx.sound(reader.serverLevel(), reader.position(), SoundEvents.ENCHANTMENT_TABLE_USE, 1, 0.6f);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        Spell spell = spell(stack);
        if (spell == null) return;
        tooltip.add(spell.displayName().withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("item.ancientarcana.ancient_unorthodox_thome.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
