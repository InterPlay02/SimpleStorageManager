package net.interplay.simplestoragemanager.integration;

import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;
import me.shedaniel.rei.api.common.registry.display.ServerDisplayRegistry;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.forge.REIPluginCommon;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultCustomShapedDisplay;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultCustomShapelessDisplay;
import net.minecraft.core.RegistryAccess;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.interplay.simplestoragemanager.recipe.StorageManagerCopyRecipe;
import net.interplay.simplestoragemanager.recipe.StorageManagerUpgradeRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Registra os displays das receitas de upgrade e duplicação no lado do servidor, para que
 * o REI os sincronize com os clientes. As receitas usam serializer customizado e
 * {@code isSpecial() == true}, então o gerador de displays padrão do REI (apenas
 * ShapedRecipe/ShapelessRecipe) não as enxerga; e desde o 1.21.2 o cliente não recebe a
 * receita inteira, então o filler de cliente sozinho não basta.
 */
@REIPluginCommon
public final class ReiUpgradeRecipePlugin implements REICommonPlugin {

    @Override
    public void registerDisplays(ServerDisplayRegistry registry) {
        registry.beginRecipeFiller(StorageManagerUpgradeRecipe.class)
                .filterType(RecipeType.CRAFTING)
                .fill(holder -> {
                    StorageManagerUpgradeRecipe recipe = holder.value();
                    List<EntryIngredient> inputs = new ArrayList<>();
                    for (Optional<Ingredient> ingredient : recipe.pattern.ingredients()) {
                        inputs.add(ingredient.map(ReiUpgradeRecipePlugin::entry)
                                .orElse(EntryIngredient.empty()));
                    }
                    List<EntryIngredient> outputs = List.of(
                            EntryIngredient.of(EntryStacks.of(recipe.getResultItem(RegistryAccess.EMPTY))));
                    return new DefaultCustomShapedDisplay(inputs, outputs, Optional.of(holder.id().identifier()),
                            recipe.pattern.width(), recipe.pattern.height());
                });
        registry.beginRecipeFiller(StorageManagerCopyRecipe.class)
                .filterType(RecipeType.CRAFTING)
                .fill(holder -> {
                    StorageManagerCopyRecipe recipe = holder.value();
                    List<EntryIngredient> inputs = new ArrayList<>();
                    for (Ingredient ingredient : recipe.getIngredients()) {
                        inputs.add(entry(ingredient));
                    }
                    List<EntryIngredient> outputs = List.of(
                            EntryIngredient.of(EntryStacks.of(recipe.getResultItem(RegistryAccess.EMPTY))));
                    return new DefaultCustomShapelessDisplay(inputs, outputs, Optional.of(holder.id().identifier()));
                });
    }

    private static EntryIngredient entry(Ingredient ingredient) {
        List<EntryStack<?>> stacks = new ArrayList<>();
        for (ItemStack stack : ingredient.display().resolveForStacks(ContextMap.EMPTY)) {
            if (!stack.isEmpty()) stacks.add(EntryStacks.of(stack));
        }
        return stacks.isEmpty() ? EntryIngredient.empty() : EntryIngredient.of(stacks);
    }
}
