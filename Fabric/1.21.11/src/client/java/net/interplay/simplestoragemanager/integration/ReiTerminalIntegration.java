package net.interplay.simplestoragemanager.integration;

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
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultCustomShapedDisplay;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultCustomShapelessDisplay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;
import net.interplay.simplestoragemanager.recipe.StorageManagerCopyRecipe;
import net.interplay.simplestoragemanager.recipe.StorageManagerUpgradeRecipe;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.ArrayList;
import java.util.List;

/**
 * Integração REI (Roughly Enough Items) do terminal, descoberta pelo entrypoint
 * {@code rei_client} do fabric.mod.json — sem anotação {@code @REIPluginClient}.
 *
 * <p>Registra o display da receita de upgrade (como na versão NeoForge 1.21.11, com
 * filler no cliente), o focused-stack provider do terminal e o transfer handler da
 * grade 3x3. O display também é registrado no lado servidor por
 * {@link ReiUpgradeRecipePlugin}, para que o REI o sincronize aos clientes.
 *
 * <p>O Storage Manager não deve ser registrado como workstation da categoria de crafting:
 * o REI interpretaria "usos" (U) do item como todas as receitas feitas naquela bancada.
 */
public final class ReiTerminalIntegration implements REIClientPlugin {

    /** Mesmo id do {@code BuiltinPlugin.CRAFTING} do REI, sem depender do artefato de plugins. */
    private static final CategoryIdentifier<Display> CRAFTING =
            CategoryIdentifier.of("minecraft", "plugins/crafting");

    /**
     * A receita de upgrade é {@code isSpecial()} para preservar os componentes do terminal e o
     * gerador padrão de displays do REI cobre apenas ShapedRecipe/ShapelessRecipe (e ignora
     * receitas especiais). Registramos um filler, igual ao da versão NeoForge 1.21.11, para que
     * o REI a exiba na categoria de crafting e o U sobre o terminal mostre essa receita.
     */
    @Override
    public void registerDisplays(DisplayRegistry registry) {
        registry.beginFiller(RecipeHolder.class)
            .filter(holder -> holder.value() instanceof StorageManagerUpgradeRecipe
                    && holder.value().getType() == RecipeType.CRAFTING)
            .fill(holder -> {
                StorageManagerUpgradeRecipe recipe = (StorageManagerUpgradeRecipe) holder.value();
                return new DefaultCustomShapedDisplay(
                    inputs(recipe.pattern.ingredients()),
                    List.of(EntryIngredient.of(EntryStacks.of(
                        recipe.getResultItem(RegistryAccess.EMPTY)))),
                    java.util.Optional.of(holder.id().identifier()),
                    recipe.pattern.width(),
                    recipe.pattern.height()
                );
            });
        // A receita de duplicação também é isSpecial(); filler próprio, shapeless.
        registry.beginFiller(RecipeHolder.class)
            .filter(holder -> holder.value() instanceof StorageManagerCopyRecipe
                    && holder.value().getType() == RecipeType.CRAFTING)
            .fill(holder -> {
                StorageManagerCopyRecipe recipe = (StorageManagerCopyRecipe) holder.value();
                return new DefaultCustomShapelessDisplay(
                    inputs(recipe.getIngredients()),
                    List.of(EntryIngredient.of(EntryStacks.of(
                        recipe.getResultItem(RegistryAccess.EMPTY)))),
                    java.util.Optional.of(holder.id().identifier())
                );
            });
    }

    /** Converte os ingredients de uma receita nas entradas esperadas pelo REI. */
    // Ingredient.items() é deprecated no 1.21.11, mas é a forma usada pelo plugin comum.
    @SuppressWarnings("deprecation")
    private static List<EntryIngredient> inputs(List<java.util.Optional<Ingredient>> ingredients) {
        List<EntryIngredient> inputs = new ArrayList<>();
        for (java.util.Optional<Ingredient> ingredient : ingredients) {
            List<EntryStack<?>> stacks = new ArrayList<>();
            ingredient.ifPresent(value -> value.items()
                    .forEach(holderItem -> stacks.add(EntryStacks.of(new ItemStack(holderItem.value())))));
            inputs.add(stacks.isEmpty() ? EntryIngredient.empty() : EntryIngredient.of(stacks));
        }
        return inputs;
    }

    @Override
    public void registerScreens(ScreenRegistry registry) {
        registry.registerFocusedStack(new TerminalFocusedStackProvider());
    }

    @Override
    public void registerTransferHandlers(TransferHandlerRegistry registry) {
        // Os 9 slots da grade são o destino do botão "+" do REI; o inventário do jogador é a fonte.
        registry.register(SimpleTransferHandler.create(
                StorageManagerGUIMenu.class,
                CRAFTING,
                new SimpleTransferHandler.IntRange(
                        StorageManagerGUIMenu.CRAFTING_GRID_START,
                        StorageManagerGUIMenu.CRAFTING_GRID_START + StorageManagerGUIMenu.CRAFTING_GRID_COUNT)));
    }

    /** Responde pelo item sob o mouse em qualquer área da GUI do terminal. */
    private static final class TerminalFocusedStackProvider implements FocusedStackProvider {

        @Override
        public dev.architectury.event.CompoundEventResult<EntryStack<?>> provide(Screen screen, Point mouse) {
            if (!(screen instanceof StorageManagerGUIScreen terminal)) {
                return pass();
            }
            // Outro viewer com o overlay ativado e o do REI desativado: o REI não pode
            // responder pelo item, senão o atalho dele abre a receita mesmo assim
            // (ver RecipeViewerPriority.reiShouldYield).
            if (RecipeViewerPriority.reiShouldYield()) {
                return blocked();
            }
            ItemStack stack = terminal.getHoveredItem(mouse.x, mouse.y);
            // Stack completa (componentes e contagem), como na versão NeoForge.
            return stack.isEmpty() ? pass() : focused(EntryStacks.of(stack));
        }

        @Override
        public double getPriority() {
            // O provider padrão do REI usa hoveredSlot e roda em prioridade -10.
            return 100.0;
        }
    }

    /**
     * A API REI 21.11.816 devolve {@code CompoundEventResult<EntryStack<?>>}. O tipo é usado
     * totalmente qualificado para não criar um import direto de architectury (dependência
     * transitiva do REI, disponível apenas quando o REI está instalado).
     */
    private static dev.architectury.event.CompoundEventResult<EntryStack<?>> focused(EntryStack<?> stack) {
        return dev.architectury.event.CompoundEventResult.interruptTrue(stack);
    }

    private static dev.architectury.event.CompoundEventResult<EntryStack<?>> pass() {
        return dev.architectury.event.CompoundEventResult.pass();
    }

    /** Interrompe a busca do REI sem item focado, sem deixar o provider padrão responder. */
    private static dev.architectury.event.CompoundEventResult<EntryStack<?>> blocked() {
        return dev.architectury.event.CompoundEventResult.<EntryStack<?>>interruptFalse(null);
    }
}
