package net.interplay.simplestoragemanager.recipe;

import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import net.interplay.simplestoragemanager.data.TerminalDataComponents;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;

/**
 * Upgrade recipe: converts a basic Storage Manager (center slot) into an Advanced Storage Manager.
 * All NBT data from the basic terminal is preserved on the result. Only a basic terminal is accepted.
 */
public class StorageManagerUpgradeRecipe implements CraftingRecipe {
    private static final int TERMINAL_SLOT = 4;

    public final ShapedRecipePattern pattern;
    private final net.minecraft.resources.ResourceLocation id;
    private final String group;
    private final CraftingBookCategory category;
    private final boolean showNotification;

    public StorageManagerUpgradeRecipe(net.minecraft.resources.ResourceLocation id, String group,
                                       CraftingBookCategory category, ShapedRecipePattern pattern,
                                       boolean showNotification) {
        this.id = id;
        this.group = group;
        this.category = category;
        this.pattern = pattern;
        this.showNotification = showNotification;
    }

    public StorageManagerUpgradeRecipe(String group, CraftingBookCategory category,
                                       ShapedRecipePattern pattern, boolean showNotification) {
        this(new net.minecraft.resources.ResourceLocation("simplestoragemanager", "storage_manager_upgrade"),
                group, category, pattern, showNotification);
    }

    public StorageManagerUpgradeRecipe(String group, CraftingBookCategory category,
                                       ShapedRecipePattern pattern) {
        this(group, category, pattern, true);
    }

    @Override
    public net.minecraft.resources.ResourceLocation getId() {
        return this.id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return StorageManagerUpgradeRecipeSerializer.INSTANCE;
    }

    @Override
    public String getGroup() {
        return this.group;
    }

    @Override
    public CraftingBookCategory category() {
        return this.category;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess access) {
        ItemStack result = new ItemStack(SimplestoragemanagerModItems.STORAGE_MANAGER.get());
        TerminalDataComponents.setAdvanced(result, true);
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return this.pattern.ingredients();
    }

    @Override
    public boolean showNotification() {
        return this.showNotification;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= this.pattern.width() && height >= this.pattern.height();
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        if (!this.pattern.matches(input)) return false;
        return isBasicTerminal(input.getItem(TERMINAL_SLOT));
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess access) {
        ItemStack terminal = input.getItem(TERMINAL_SLOT);
        if (!isBasicTerminal(terminal)) return ItemStack.EMPTY;
        ItemStack result = terminal.copy();
        TerminalDataComponents.setAdvanced(result, true);
        return result;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    private static boolean isBasicTerminal(ItemStack stack) {
        return stack.is(SimplestoragemanagerModItems.STORAGE_MANAGER.get())
                && !TerminalDataComponents.isAdvanced(stack);
    }

    public static final class StorageManagerUpgradeRecipeSerializer
            implements RecipeSerializer<StorageManagerUpgradeRecipe> {
        public static final StorageManagerUpgradeRecipeSerializer INSTANCE =
                new StorageManagerUpgradeRecipeSerializer();

        private StorageManagerUpgradeRecipeSerializer() {
        }

        @Override
        public StorageManagerUpgradeRecipe fromJson(net.minecraft.resources.ResourceLocation id, JsonObject json) {
            String group = GsonHelper.getAsString(json, "group", "");
            CraftingBookCategory category = CraftingBookCategory.CODEC.byName(
                    GsonHelper.getAsString(json, "category", null), CraftingBookCategory.MISC);
            ShapedRecipePattern pattern = ShapedRecipePattern.fromJson(json);
            boolean showNotification = GsonHelper.getAsBoolean(json, "show_notification", true);
            return new StorageManagerUpgradeRecipe(id, group, category, pattern, showNotification);
        }

        @Override
        public StorageManagerUpgradeRecipe fromNetwork(net.minecraft.resources.ResourceLocation id,
                                                       FriendlyByteBuf buffer) {
            String group = buffer.readUtf();
            CraftingBookCategory category = buffer.readEnum(CraftingBookCategory.class);
            ShapedRecipePattern pattern = ShapedRecipePattern.read(buffer);
            boolean showNotification = buffer.readBoolean();
            return new StorageManagerUpgradeRecipe(id, group, category, pattern, showNotification);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, StorageManagerUpgradeRecipe recipe) {
            buffer.writeUtf(recipe.group);
            buffer.writeEnum(recipe.category);
            ShapedRecipePattern.write(buffer, recipe.pattern);
            buffer.writeBoolean(recipe.showNotification);
        }
    }
}
