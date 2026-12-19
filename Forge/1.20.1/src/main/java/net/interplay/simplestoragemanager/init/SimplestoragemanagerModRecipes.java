package net.interplay.simplestoragemanager.init;

import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.recipe.StorageManagerCopyRecipe;
import net.interplay.simplestoragemanager.recipe.StorageManagerUpgradeRecipe;

public final class SimplestoragemanagerModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> REGISTRY =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, SimplestoragemanagerMod.MODID);

    public static final RegistryObject<RecipeSerializer<StorageManagerUpgradeRecipe>> STORAGE_MANAGER_UPGRADE =
            REGISTRY.register("storage_manager_upgrade",
                    () -> StorageManagerUpgradeRecipe.StorageManagerUpgradeRecipeSerializer.INSTANCE);

    public static final RegistryObject<RecipeSerializer<StorageManagerCopyRecipe>> STORAGE_MANAGER_COPY =
            REGISTRY.register("storage_manager_copy",
                    () -> StorageManagerCopyRecipe.StorageManagerCopyRecipeSerializer.INSTANCE);

    private SimplestoragemanagerModRecipes() {
    }
}
