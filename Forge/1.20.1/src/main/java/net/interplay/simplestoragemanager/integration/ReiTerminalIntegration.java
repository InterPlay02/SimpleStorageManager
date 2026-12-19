package net.interplay.simplestoragemanager.integration;

import dev.architectury.event.CompoundEventResult;
import me.shedaniel.math.Point;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.screen.FocusedStackProvider;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry;
import me.shedaniel.rei.api.client.registry.transfer.simple.SimpleTransferHandler;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.forge.REIPluginClient;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultCustomShapedDisplay;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultCustomShapelessDisplay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;
import net.interplay.simplestoragemanager.recipe.ShapedRecipePattern;
import net.interplay.simplestoragemanager.recipe.StorageManagerCopyRecipe;
import net.interplay.simplestoragemanager.recipe.StorageManagerUpgradeRecipe;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.ArrayList;
import java.util.List;

/**
 * REI (Roughly Enough Items) 12.x integration for the Simple Storage Manager terminal.
 *
 * <p>Adapted from NeoForge 1.21.1 to Forge 1.20.1: REI 12 passes the recipe itself (not a
 * RecipeHolder) to recipe fillers. The terminal item is deliberately not registered as a
 * crafting workstation so the U shortcut shows the upgrade recipe rather than all crafting
 * recipes.</p>
 */
@REIPluginClient
public final class ReiTerminalIntegration implements REIClientPlugin {

    /** Same identifier as REI's {@code BuiltinPlugin.CRAFTING}; declared locally to avoid a hard dependency. */
    private static final CategoryIdentifier<Display> CRAFTING =
            CategoryIdentifier.of("minecraft", "plugins/crafting");

    /**
     * A receita de upgrade é {@code isSpecial()} para preservar os dados do terminal e o gerador
     * padrão de displays do REI cobre apenas ShapedRecipe/ShapelessRecipe. Registramos um filler
     * para que o REI a exiba na categoria de crafting.
     */
    @Override
    public void registerDisplays(DisplayRegistry registry) {
        registry.registerRecipeFiller(
                StorageManagerUpgradeRecipe.class,
                RecipeType.CRAFTING,
                recipe -> new DefaultCustomShapedDisplay(
                        recipe,
                        inputs(recipe.pattern.ingredients()),
                        List.of(EntryIngredient.of(EntryStacks.of(
                                recipe.getResultItem(RegistryAccess.EMPTY)))),
                        recipe.pattern.width(),
                        recipe.pattern.height()));
        // The copy recipe is special for the same reason (it carries a fresh terminal id).
        registry.registerRecipeFiller(
                StorageManagerCopyRecipe.class,
                RecipeType.CRAFTING,
                recipe -> new DefaultCustomShapelessDisplay(
                        recipe,
                        inputs(recipe.getIngredients()),
                        List.of(EntryIngredient.of(EntryStacks.of(
                                recipe.getResultItem(RegistryAccess.EMPTY))))));
    }

    /**
     * Não registramos o item do terminal como workstation de crafting: isso faria o U mostrar
     * todas as receitas da categoria em vez da receita onde o terminal é ingrediente.
     */

    @Override
    public void registerScreens(ScreenRegistry registry) {
        registry.registerFocusedStack(new TerminalFocusedStackProvider());
    }

    @Override
    public void registerTransferHandlers(TransferHandlerRegistry registry) {
        // Vanilla CraftingMenu uses IntRange(1, 10) (slots 1..9 = 3x3 grid, slot 0 = result).
        // The terminal keeps the same layout in its own slots, just at different indices.
        // The 3-argument create() overload uses player.getInventory() as the ingredient source.
        registry.register(SimpleTransferHandler.create(
                StorageManagerGUIMenu.class,
                CRAFTING,
                new SimpleTransferHandler.IntRange(
                        StorageManagerGUIMenu.CRAFTING_GRID_START,
                        StorageManagerGUIMenu.CRAFTING_GRID_START + StorageManagerGUIMenu.CRAFTING_GRID_COUNT)));
    }

    /** Converte os ingredients de uma receita nas entradas esperadas pelo REI. */
    private static List<EntryIngredient> inputs(net.minecraft.core.NonNullList<Ingredient> ingredients) {
        List<EntryIngredient> inputs = new ArrayList<>();
        for (Ingredient ingredient : ingredients) {
            List<EntryStack<?>> stacks = new ArrayList<>();
            for (ItemStack stack : ingredient.getItems()) {
                if (!stack.isEmpty()) stacks.add(EntryStacks.of(stack));
            }
            inputs.add(stacks.isEmpty() ? EntryIngredient.empty() : EntryIngredient.of(stacks));
        }
        return inputs;
    }

    /**
     * Resolves the stack under the mouse from the terminal's crafting grid, the player's personal
     * inventory and the remote inventories (snapshots), so REI's shortcut keys work on hover.
     */
    private static final class TerminalFocusedStackProvider implements FocusedStackProvider {

        @Override
        public CompoundEventResult<EntryStack<?>> provide(Screen screen, Point mouse) {
            if (!(screen instanceof StorageManagerGUIScreen terminal)) {
                return CompoundEventResult.pass();
            }
            ItemStack stack = terminal.getHoveredItem(mouse.x, mouse.y);
            if (stack.isEmpty()) {
                return CompoundEventResult.pass();
            }
            // Use a clean stack for lookup: connected terminals carry NBT that the recipe
            // outputs do not have, which prevents R from finding their crafting recipes.
            return CompoundEventResult.<EntryStack<?>>interruptTrue(
                    EntryStacks.of(new ItemStack(stack.getItem())));
        }

        @Override
        public double getPriority() {
            // REI's default provider uses hoveredSlot and runs at priority -10. The terminal
            // draws its slots at custom coordinates, so this provider must run first.
            return 100.0;
        }
    }
}
