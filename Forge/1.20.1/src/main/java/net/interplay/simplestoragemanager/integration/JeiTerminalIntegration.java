package net.interplay.simplestoragemanager.integration;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.gui.ingredient.ICraftingGridHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.extensions.vanilla.crafting.ICraftingCategoryExtension;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.IVanillaCategoryExtensionRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModMenus;
import net.interplay.simplestoragemanager.recipe.ShapedRecipePattern;
import net.interplay.simplestoragemanager.recipe.StorageManagerCopyRecipe;
import net.interplay.simplestoragemanager.recipe.StorageManagerUpgradeRecipe;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.List;
import java.util.Optional;

/**
 * JEI (Just Enough Items) 15.x integration for the Simple Storage Manager terminal.
 *
 * <p>Adapted from NeoForge 1.21.1 to Forge 1.20.1. JEI 15 no longer passes a RecipeHolder to
 * crafting category extensions, so the extension keeps a reference to the recipe it was created
 * for. The terminal itself is deliberately NOT registered as a crafting catalyst: that would
 * make the "uses" (U) shortcut show every crafting recipe instead of the upgrade recipe.</p>
 */
@JeiPlugin
public final class JeiTerminalIntegration implements IModPlugin {

    public static final ResourceLocation PLUGIN_UID =
            new ResourceLocation(SimplestoragemanagerMod.MODID, "jei_plugin");

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    /**
     * A receita de upgrade é {@code isSpecial()} de propósito: o resultado copia o terminal de
     * entrada para preservar seus dados (configuração, filtros, cadeado, etc.). A extensão padrão
     * de crafting do JEI ignora receitas {@code isSpecial()}, então registramos uma extensão
     * específica para que o JEI a exiba na categoria de crafting.
     */
    @Override
    public void registerVanillaCategoryExtensions(IVanillaCategoryExtensionRegistration registration) {
        registration.getCraftingCategory().addCategoryExtension(
                StorageManagerUpgradeRecipe.class,
                recipe -> new ShapedRecipeExtension(recipe.pattern, recipe.getResultItem(RegistryAccess.EMPTY)));
        registration.getCraftingCategory().addCategoryExtension(
                StorageManagerCopyRecipe.class,
                recipe -> new ShapedRecipeExtension(
                        new ShapedRecipePattern(2, 1, recipe.getIngredients()),
                        recipe.getResultItem(RegistryAccess.EMPTY)));
    }

    /**
     * Não registramos o Storage Manager como catalyst/estadora de crafting: se fizéssemos isso,
     * o atalho "usos" (U) sobre o item mostraria todas as receitas de crafting do jogo em vez da
     * receita de upgrade onde o terminal é ingrediente.
     */

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        MenuType<StorageManagerGUIMenu> menuType = SimplestoragemanagerModMenus.STORAGE_MANAGER_GUI.get();
        registration.addRecipeTransferHandler(
                StorageManagerGUIMenu.class,
                menuType,
                RecipeTypes.CRAFTING,
                StorageManagerGUIMenu.CRAFTING_GRID_START,
                StorageManagerGUIMenu.CRAFTING_GRID_COUNT,
                StorageManagerGUIMenu.PLAYER_INVENTORY_START,
                StorageManagerGUIMenu.PLAYER_INVENTORY_COUNT
        );
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(
                StorageManagerGUIScreen.class,
                new TerminalGuiHandler()
        );
    }

    /** Extensão que faz o JEI exibir as receitas especiais (special) como receitas moldadas. */
    private static final class ShapedRecipeExtension implements ICraftingCategoryExtension {

        private final ShapedRecipePattern pattern;
        private final ItemStack result;

        private ShapedRecipeExtension(ShapedRecipePattern pattern, ItemStack result) {
            this.pattern = pattern;
            this.result = result;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, ICraftingGridHelper craftingGridHelper,
                              IFocusGroup focuses) {
            craftingGridHelper.createAndSetOutputs(builder, List.of(result));
            craftingGridHelper.createAndSetIngredients(
                    builder, pattern.ingredients(), pattern.width(), pattern.height());
        }

        @Override
        public int getWidth() {
            return pattern.width();
        }

        @Override
        public int getHeight() {
            return pattern.height();
        }
    }

    /**
     * GUI container handler that exposes item stacks under the mouse in the terminal screen to
     * JEI, so keyboard shortcuts (R = recipes, U = uses, favorite) work when hovering over items
     * in the terminal's player inventory and crafting grid slots.
     */
    private static final class TerminalGuiHandler implements IGuiContainerHandler<StorageManagerGUIScreen> {

        @Override
        public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(
                IClickableIngredientFactory builder,
                StorageManagerGUIScreen screen,
                double mouseX,
                double mouseY
        ) {
            ItemStack stack = screen.getHoveredItem(mouseX, mouseY);
            if (stack.isEmpty()) {
                return Optional.empty();
            }
            Rect2i area = screen.getHoveredSlotRect(mouseX, mouseY);
            if (area == null) {
                return Optional.empty();
            }
            // Recipe focus must ignore the terminal's runtime NBT, otherwise R cannot match
            // the plain ItemStack produced by the crafting recipes.
            return builder.createBuilder(new ItemStack(stack.getItem())).buildWithArea(area);
        }
    }
}
