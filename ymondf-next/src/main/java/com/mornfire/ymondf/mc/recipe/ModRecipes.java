package com.mornfire.ymondf.mc.recipe;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.registry.RegistryIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ModId.MOD_ID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MoonScrollRecipe>> MOON_SCROLL =
            SERIALIZERS.register(RegistryIds.RECIPE_SERIALIZER_MOON_SCROLL,
                    () -> new SimpleCraftingRecipeSerializer<>(MoonScrollRecipe::new));

    private ModRecipes() {
    }
}
