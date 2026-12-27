package com.ancientarcana.recipe;

import com.ancientarcana.registry.ModRecipes;
import com.google.gson.JsonObject;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * Shapeless recipe of a supreme piece. Several of its ingredients may be enchanted, so the recipe says which one is the {@code base}:
 * only its name and the enchantments that suit the result go on. Everything else about the old pieces is spent.
 */
public final class TranscendRecipe extends ShapelessRecipe {
    private final Ingredient base;

    private TranscendRecipe(ShapelessRecipe recipe, Ingredient base) {
        super(recipe.getId(), recipe.getGroup(), recipe.category(), recipe.getResultItem(RegistryAccess.EMPTY), recipe.getIngredients());
        this.base = base;
    }

    public Ingredient base() { return base; }
    @Override public RecipeSerializer<?> getSerializer() { return ModRecipes.TRANSCEND.get(); }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess registries) {
        ItemStack result = super.assemble(grid, registries);
        for (ItemStack old : grid.getItems()) {
            if (!base.test(old)) continue;
            var enchantments = EnchantmentHelper.getEnchantments(old);
            enchantments.keySet().removeIf(e -> !e.canEnchant(result));
            if (!enchantments.isEmpty()) EnchantmentHelper.setEnchantments(enchantments, result);
            if (old.hasCustomHoverName()) result.setHoverName(old.getHoverName());
            break;
        }
        return result;
    }

    public static final class Serializer extends ShapelessRecipe.Serializer {
        @Override public ShapelessRecipe fromJson(ResourceLocation id, JsonObject json) { return new TranscendRecipe(super.fromJson(id, json), Ingredient.fromJson(GsonHelper.getNonNull(json, "base"))); }
        @Override
        public ShapelessRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            Ingredient base = Ingredient.fromNetwork(buf);
            return new TranscendRecipe(super.fromNetwork(id, buf), base);
        }
        @Override
        public void toNetwork(FriendlyByteBuf buf, ShapelessRecipe recipe) {
            ((TranscendRecipe) recipe).base.toNetwork(buf);
            super.toNetwork(buf, recipe);
        }
    }
}
