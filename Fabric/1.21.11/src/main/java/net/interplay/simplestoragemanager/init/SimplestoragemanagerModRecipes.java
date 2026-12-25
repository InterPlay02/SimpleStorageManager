package net.interplay.simplestoragemanager.init;

import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.recipe.StorageManagerCopyRecipe;
import net.interplay.simplestoragemanager.recipe.StorageManagerUpgradeRecipe;

/** Registers the special recipe that upgrades a terminal in the crafting grid. */
public final class SimplestoragemanagerModRecipes {
    public static final RecipeSerializer<StorageManagerUpgradeRecipe> STORAGE_MANAGER_UPGRADE =
            StorageManagerUpgradeRecipe.StorageManagerUpgradeRecipeSerializer.INSTANCE;
    public static final RecipeSerializer<StorageManagerCopyRecipe> STORAGE_MANAGER_COPY =
            StorageManagerCopyRecipe.StorageManagerCopyRecipeSerializer.INSTANCE;

    private SimplestoragemanagerModRecipes() { }

    public static void register() {
        // BuiltInRegistries holds the live registry; Registries only holds resource keys.
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
                Identifier.fromNamespaceAndPath(SimplestoragemanagerMod.MODID, "storage_manager_upgrade"),
                STORAGE_MANAGER_UPGRADE);
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
                Identifier.fromNamespaceAndPath(SimplestoragemanagerMod.MODID, "storage_manager_copy"),
                STORAGE_MANAGER_COPY);
        // Desde o 1.21.2 as receitas ficam no servidor e o cliente só recebe os displays.
        // O JEI sincroniza apenas os serializers vanilla (namespace minecraft) via Fabric API;
        // sem sincronizar o nosso, o cliente nunca vê a receita de upgrade e o JEI não a
        // mostra ao apertar U sobre o Storage Manager. No NeoForge as receitas já são
        // sincronizadas inteiras para o cliente.
        RecipeSynchronization.synchronizeRecipeSerializer(STORAGE_MANAGER_UPGRADE);
        RecipeSynchronization.synchronizeRecipeSerializer(STORAGE_MANAGER_COPY);
    }
}
