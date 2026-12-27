package com.ancientarcana.registry;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.recipe.TranscendRecipe;
import com.ancientarcana.recipe.UpgradeRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, AncientArcana.MOD_ID);
    public static final RegistryObject<UpgradeRecipe.Serializer> UPGRADE = SERIALIZERS.register("upgrade", UpgradeRecipe.Serializer::new);

    public static final RegistryObject<TranscendRecipe.Serializer> TRANSCEND = SERIALIZERS.register("transcend", TranscendRecipe.Serializer::new);
    private ModRecipes() {}
}
