package net.interplay.simplestoragemanager.integration;

import java.util.ArrayList;
import java.util.List;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.EmiStackProvider;
import dev.emi.emi.api.recipe.EmiCraftingRecipe;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.VanillaEmiRecipeCategories;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.EmiStackInteraction;
import dev.emi.emi.api.widget.Bounds;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModMenus;
import net.interplay.simplestoragemanager.recipe.StorageManagerCopyRecipe;
import net.interplay.simplestoragemanager.recipe.StorageManagerUpgradeRecipe;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

/**
 * EMI 1.1.x (Forge 1.20.1) integration for the Simple Storage Manager terminal.
 *
 * <p>The nine crafting-grid slots are the crafting destination; the crafting grid plus the
 * player's inventory are the ingredient sources. The server remains the authority for the
 * actual transfer. No workstation/catalyst is registered for the terminal.</p>
 */
@EmiEntrypoint
public final class EmiTerminalIntegration implements EmiPlugin {

    @Override
    public void register(EmiRegistry registry) {
        registry.addScreenBoundsProvider(StorageManagerGUIScreen.class, EmiTerminalIntegration::getScreenBounds);
        registry.addGenericScreenBoundsProvider(screen -> {
            if (screen instanceof StorageManagerGUIScreen sms) {
                return getScreenBounds(sms);
            }
            return Bounds.EMPTY;
        });
        registry.<StorageManagerGUIMenu>addRecipeHandler(
                SimplestoragemanagerModMenus.STORAGE_MANAGER_GUI.get(), new TerminalEmiRecipeHandler());
        registry.addStackProvider(StorageManagerGUIScreen.class, new TerminalStackProvider());
        registerUpgradeRecipe(registry);
        registerCopyRecipe(registry);
    }

    /**
     * The upgrade recipe is {@code isSpecial()} and copies NBT from the input terminal, so EMI's
     * vanilla recipe conversion does not pick it up. Register it explicitly as a normal 3x3
     * crafting recipe. No workstation/catalyst is added: U on the terminal must show only this
     * recipe, never every crafting recipe in the modpack.
     */
    private static void registerUpgradeRecipe(EmiRegistry registry) {
        // EMI requires a synthetic ID (with a leading slash) for hand-built recipes; using the
        // real recipe ID collides with EMI's own vanilla conversion of the same recipe.
        ResourceLocation id = new ResourceLocation("minecraft",
                "/crafting/simplestoragemanager/storage_manager_upgrade");
        registry.addDeferredRecipes(recipes -> registry.getRecipeManager().byKey(id).ifPresent(recipe -> {
            if (!(recipe instanceof StorageManagerUpgradeRecipe upgrade)) {
                return;
            }
            List<EmiIngredient> inputs = new ArrayList<>();
            for (Ingredient ingredient : upgrade.pattern.ingredients()) {
                inputs.add(ingredient.isEmpty() ? EmiStack.EMPTY : EmiIngredient.of(ingredient));
            }
            ItemStack result = upgrade.getResultItem(RegistryAccess.EMPTY);
            recipes.accept(new EmiCraftingRecipe(inputs,
                    EmiStack.of(new ItemStack(result.getItem())), id));
        }));
    }

    /** Same treatment as the upgrade recipe: the copy recipe is {@code isSpecial()}. */
    private static void registerCopyRecipe(EmiRegistry registry) {
        ResourceLocation id = new ResourceLocation("minecraft",
                "/crafting/simplestoragemanager/storage_manager_copy");
        registry.addDeferredRecipes(recipes -> registry.getRecipeManager().byKey(id).ifPresent(recipe -> {
            if (!(recipe instanceof StorageManagerCopyRecipe copy)) {
                return;
            }
            List<EmiIngredient> inputs = new ArrayList<>();
            for (Ingredient ingredient : copy.getIngredients()) {
                inputs.add(ingredient.isEmpty() ? EmiStack.EMPTY : EmiIngredient.of(ingredient));
            }
            ItemStack result = copy.getResultItem(RegistryAccess.EMPTY);
            recipes.accept(new EmiCraftingRecipe(inputs,
                    EmiStack.of(new ItemStack(result.getItem())), id));
        }));
    }

    private static Bounds getScreenBounds(StorageManagerGUIScreen screen) {
        return new Bounds(screen.getGuiLeft(), screen.getGuiTop(), screen.getXSize(), screen.getYSize());
    }

    /** Like the vanilla crafting-table handler: sources are the grid followed by the player's inventory. */
    private static final class TerminalEmiRecipeHandler implements StandardRecipeHandler<StorageManagerGUIMenu> {

        @Override
        public List<Slot> getInputSources(StorageManagerGUIMenu handler) {
            List<Slot> sources = new ArrayList<>();
            for (int i = 0; i < 9; i++) {
                sources.add(handler.getSlot(handler.craftingGridStart + i));
            }
            for (int p = 0; p < 36; p++) {
                sources.add(handler.getSlot(handler.mainInventoryStart + p));
            }
            return List.copyOf(sources);
        }

        @Override
        public List<Slot> getCraftingSlots(StorageManagerGUIMenu handler) {
            List<Slot> slots = new ArrayList<>();
            for (int i = 0; i < 9; i++) {
                slots.add(handler.getSlot(handler.craftingGridStart + i));
            }
            return List.copyOf(slots);
        }

        @Override
        public Slot getOutputSlot(StorageManagerGUIMenu handler) {
            return handler.slots.get(handler.craftingResultIndex);
        }

        @Override
        public boolean supportsRecipe(EmiRecipe recipe) {
            return recipe.getCategory() == VanillaEmiRecipeCategories.CRAFTING && recipe.supportsRecipeTree();
        }
    }

    /**
     * EMI stack provider for the terminal screen. Resolves the item under the mouse cursor from
     * the crafting grid, player inventory and remote snapshots. The interaction is not clickable
     * so left/right clicks are handled by the menu (essential for connected inventories); R/U
     * still resolve the hovered stack.
     */
    private static final class TerminalStackProvider implements EmiStackProvider<StorageManagerGUIScreen> {

        @Override
        public EmiStackInteraction getStackAt(StorageManagerGUIScreen screen, int mouseX, int mouseY) {
            ItemStack stack = screen.getHoveredItem(mouseX, mouseY);
            if (stack.isEmpty()) {
                return EmiStackInteraction.EMPTY;
            }
            // Receipt lookup must use a clean stack: the terminal carries NBT (id/advanced/
            // upgrades) that does not exist on the recipe output and breaks the match.
            return new EmiStackInteraction(EmiStack.of(new ItemStack(stack.getItem())), null, false);
        }
    }
}
