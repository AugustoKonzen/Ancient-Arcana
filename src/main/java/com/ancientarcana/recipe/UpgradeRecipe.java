package com.ancientarcana.recipe;

import com.ancientarcana.registry.ModRecipes;
import com.google.gson.JsonObject;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/** Shapeless recipe whose only ingredient with durability becomes the result, keeping its enchantments, name and proportion of wear. */
public final class UpgradeRecipe extends ShapelessRecipe {
    private UpgradeRecipe(ShapelessRecipe recipe) {
        super(recipe.getId(), recipe.getGroup(), recipe.category(), recipe.getResultItem(RegistryAccess.EMPTY), recipe.getIngredients());
    }

    @Override public RecipeSerializer<?> getSerializer() { return ModRecipes.UPGRADE.get(); }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess registries) {
        ItemStack result = super.assemble(grid, registries);
        for (ItemStack old : grid.getItems()) if (old.isDamageableItem()) return upgrade(old, result);
        return result;
    }

    private static ItemStack upgrade(ItemStack old, ItemStack result) {
        CompoundTag tag = old.getTag();
        if (tag == null) return result;
        result.setTag(tag.copy());
        // The pattern of a decorated shield, which the new one cannot show.
        result.removeTagKey(BlockItem.BLOCK_ENTITY_TAG);
        int damage = (int) Math.round((double) old.getDamageValue() * result.getMaxDamage() / old.getMaxDamage());
        result.removeTagKey(ItemStack.TAG_DAMAGE);
        if (damage > 0) result.setDamageValue(Math.min(damage, result.getMaxDamage() - 1));
        return result;
    }

    public static final class Serializer extends ShapelessRecipe.Serializer {
        @Override public ShapelessRecipe fromJson(ResourceLocation id, JsonObject json) { return new UpgradeRecipe(super.fromJson(id, json)); }
        @Override public ShapelessRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) { return new UpgradeRecipe(super.fromNetwork(id, buf)); }
    }
}
