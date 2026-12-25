package net.interplay.simplestoragemanager.integration;

import mezz.jei.api.IModPlugin;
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
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModMenus;
import net.interplay.simplestoragemanager.recipe.StorageManagerCopyRecipe;
import net.interplay.simplestoragemanager.recipe.StorageManagerUpgradeRecipe;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JEI (Just Enough Items) integration for the Simple Storage Manager terminal.
 *
 * <p>Adaptado da integração NeoForge 1.21.1: no Fabric o plugin é descoberto pelo
 * entrypoint {@code jei_mod_plugin} do fabric.mod.json (sem a anotação {@code @JeiPlugin})
 * e esta classe fica no source set {@code client}, porque referencia a tela do terminal.
 * Registra as mesmas três features da versão NeoForge:
 *
 * <ul>
 *   <li>Uma extensão da categoria de crafting para a receita de upgrade. Essa receita é
 *       {@code isSpecial()} porque preserva os componentes do terminal, e a extensão padrão
 *       do JEI ignora receitas especiais. O terminal deliberadamente NÃO é registrado como
 *       catalyst de crafting: isso faria o atalho "usos" (U) mostrar todas as receitas de
 *       crafting em vez da receita de upgrade.</li>
 *   <li>Um recipe transfer handler para o menu do terminal, expondo a grade 3x3 como slots
 *       de receita do JEI e o inventário do jogador (principal + hotbar) como fonte de
 *       ingredientes. Isso faz a lista de ingredientes do JEI acompanhar os itens do jogador
 *       com a GUI do terminal aberta e faz o botão "[+] mover itens para a grade" mirar a
 *       grade do terminal.</li>
 *   <li>Um GUI container handler que diz ao JEI qual item está sob o mouse nos slots da tela
 *       do terminal. Isso faz os atalhos do JEI (R = receitas, U = usos e a tecla de
 *       favorito) funcionarem sobre itens do inventário do jogador, da grade de craft, do
 *       resultado e dos inventários conectados (snapshots).</li>
 * </ul>
 *
 * <p>O servidor continua sendo a autoridade da transferência de itens. O mod funciona sem o
 * JEI instalado; esta classe só é carregada quando o JEI está presente.
 */
public final class JeiTerminalIntegration implements IModPlugin {

    public static final Identifier PLUGIN_UID =
            Identifier.fromNamespaceAndPath(SimplestoragemanagerMod.MODID, "jei_plugin");

    @Override
    public Identifier getPluginUid() {
        return PLUGIN_UID;
    }

    /**
     * A receita de upgrade é {@code isSpecial()} de propósito: o resultado copia o terminal de
     * entrada para preservar seus componentes (configuração, filtros, cadeado, etc.). A extensão
     * padrão de crafting do JEI ignora receitas {@code isSpecial()}, então registramos uma
     * extensão específica para que o JEI a exiba na categoria de crafting.
     */
    @Override
    public void registerVanillaCategoryExtensions(IVanillaCategoryExtensionRegistration registration) {
        registration.getCraftingCategory().addExtension(
            StorageManagerUpgradeRecipe.class,
            new UpgradeRecipeExtension()
        );
        // A receita de duplicação também é isSpecial(); sem extensão própria o JEI a ignora.
        registration.getCraftingCategory().addExtension(
            StorageManagerCopyRecipe.class,
            new CopyRecipeExtension()
        );
    }

    /**
     * Não registramos o Storage Manager como catalyst/estação de crafting: se fizéssemos isso,
     * o atalho "usos" (U) sobre o item mostraria todas as receitas de crafting do jogo em vez da
     * receita de upgrade onde o terminal é ingrediente.
     */
    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        MenuType<StorageManagerGUIMenu> menuType = SimplestoragemanagerModMenus.STORAGE_MANAGER_GUI;
        registration.addRecipeTransferHandler(
            StorageManagerGUIMenu.class,
            menuType,
            RecipeTypes.CRAFTING,
            // Recipe slots: the 9 terminal crafting-grid slots (destination for JEI's "[+] move items
            // to crafting grid" button).
            StorageManagerGUIMenu.CRAFTING_GRID_START,
            StorageManagerGUIMenu.CRAFTING_GRID_COUNT,
            // Inventory slots: the player's main inventory + hotbar (sources for JEI's "[+]" button
            // and tracked by JEI's ingredient list so the recipe keybinding sees the player's items).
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

    /** Extensão que faz o JEI exibir a receita de upgrade (special) como uma receita moldada. */
    private static final class UpgradeRecipeExtension
            implements ICraftingCategoryExtension<StorageManagerUpgradeRecipe> {

        @Override
        public List<SlotDisplay> getIngredients(RecipeHolder<StorageManagerUpgradeRecipe> recipeHolder) {
            // No 1.21.11 os ingredientes do pattern são Optional<Ingredient>; cada posição
            // vira o SlotDisplay do ingrediente (ou vazio), preservando os espaços da grade.
            List<SlotDisplay> ingredients = new ArrayList<>();
            for (Optional<Ingredient> ingredient : recipeHolder.value().pattern.ingredients()) {
                ingredients.add(ingredient.map(Ingredient::display)
                        .orElse(SlotDisplay.Empty.INSTANCE));
            }
            return ingredients;
        }

        @Override
        public void setRecipe(RecipeHolder<StorageManagerUpgradeRecipe> recipeHolder,
                              IRecipeLayoutBuilder builder,
                              ICraftingGridHelper craftingGridHelper,
                              IFocusGroup focuses) {
            StorageManagerUpgradeRecipe recipe = recipeHolder.value();
            craftingGridHelper.createAndSetOutputs(
                builder, List.of(recipe.getResultItem(RegistryAccess.EMPTY)));
            craftingGridHelper.createAndSetIngredientsFromDisplays(
                builder, getIngredients(recipeHolder), recipe.pattern.width(), recipe.pattern.height());
        }

        @Override
        public int getWidth(RecipeHolder<StorageManagerUpgradeRecipe> recipeHolder) {
            return recipeHolder.value().pattern.width();
        }

        @Override
        public int getHeight(RecipeHolder<StorageManagerUpgradeRecipe> recipeHolder) {
            return recipeHolder.value().pattern.height();
        }

        @Override
        public boolean isHandled(RecipeHolder<StorageManagerUpgradeRecipe> recipeHolder) {
            return true;
        }
    }

    /**
     * Extensão que faz o JEI exibir a receita de duplicação (special, shapeless).
     * O {@code setRecipe} padrão da interface usa o {@code display()} da receita;
     * largura/altura 0 é o layout shapeless.
     */
    private static final class CopyRecipeExtension
            implements ICraftingCategoryExtension<StorageManagerCopyRecipe> {

        @Override
        public List<SlotDisplay> getIngredients(RecipeHolder<StorageManagerCopyRecipe> recipeHolder) {
            return recipeHolder.value().getIngredients().stream()
                    .map(ingredient -> ingredient.map(Ingredient::display)
                            .orElse(SlotDisplay.Empty.INSTANCE))
                    .toList();
        }

        @Override
        public boolean isHandled(RecipeHolder<StorageManagerCopyRecipe> recipeHolder) {
            return true;
        }
    }

    /**
     * GUI container handler that exposes item stacks under the mouse in the terminal screen
     * to JEI, so keyboard shortcuts (R = recipes, U = uses, favorite) work when hovering
     * over items in the terminal's player inventory and crafting grid slots.
     *
     * <p>The hit-test goes through {@link StorageManagerGUIScreen#getHoveredItem}, which resolves
     * the terminal crafting grid, the player's personal inventory, the crafting result and the
     * remote inventories (snapshots) under the cursor. That way the shortcut keys also work for
     * items that live inside connected inventories.</p>
     */
    private static final class TerminalGuiHandler implements IGuiContainerHandler<StorageManagerGUIScreen> {

        @Override
        public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(
            IClickableIngredientFactory builder,
            StorageManagerGUIScreen screen,
            double mouseX,
            double mouseY
        ) {
            // Outro viewer é o vencedor e o overlay do JEI está desativado: o JEI não pode
            // responder pelo item, senão o atalho dele abre a receita mesmo assim
            // (ver RecipeViewerPriority.jeiShouldYield).
            if (RecipeViewerPriority.jeiShouldYield()) {
                return Optional.empty();
            }
            ItemStack stack = screen.getHoveredItem(mouseX, mouseY);
            if (stack.isEmpty()) {
                return Optional.empty();
            }
            Rect2i area = screen.getHoveredSlotRect(mouseX, mouseY);
            if (area == null) {
                return Optional.empty();
            }
            return builder.createBuilder(stack).buildWithArea(area);
        }
    }
}
