package net.interplay.simplestoragemanager.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.resources.ResourceLocation;
import net.interplay.simplestoragemanager.data.TerminalDataComponents;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.interplay.simplestoragemanager.world.TerminalSavedData;

import java.util.Objects;
import java.util.UUID;

/** Shapeless recipe that clones persistent settings from a configured terminal into a blank one. */
public class StorageManagerCopyRecipe implements CraftingRecipe {
    private final ResourceLocation id;
    private final NonNullList<Ingredient> ingredients;
    private final String group;
    private final CraftingBookCategory category;
    private final boolean showNotification;

    public StorageManagerCopyRecipe(ResourceLocation id, String group, CraftingBookCategory category,
                                    NonNullList<Ingredient> ingredients, boolean showNotification) {
        this.id = id;
        this.group = group;
        this.category = category;
        this.ingredients = ingredients;
        this.showNotification = showNotification;
    }

    public StorageManagerCopyRecipe(String group, CraftingBookCategory category,
                                    NonNullList<Ingredient> ingredients, boolean showNotification) {
        this(new ResourceLocation("simplestoragemanager", "storage_manager_copy"), group, category, ingredients, showNotification);
    }

    @Override public ResourceLocation getId() { return id; }
    @Override public RecipeSerializer<?> getSerializer() { return StorageManagerCopyRecipeSerializer.INSTANCE; }
    @Override public String getGroup() { return group; }
    @Override public CraftingBookCategory category() { return category; }
    @Override public ItemStack getResultItem(RegistryAccess access) { return new ItemStack(SimplestoragemanagerModItems.STORAGE_MANAGER.get()); }
    @Override public NonNullList<Ingredient> getIngredients() { return ingredients; }
    @Override public boolean showNotification() { return showNotification; }
    @Override public boolean canCraftInDimensions(int width, int height) { return width >= 2 && height >= 2; }

    // Server-side matches() classification, reused by assemble()/getRemainingItems() which
    // receive no Level. Both are called back-to-back by the crafting menus on the same thread.
    private static final ThreadLocal<Match> LAST_SERVER_MATCH = new ThreadLocal<>();

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        if (input.getContainerSize() < 4) {
            LAST_SERVER_MATCH.remove();
            return false;
        }
        TerminalSavedData data = level instanceof ServerLevel serverLevel ? TerminalSavedData.get(serverLevel) : null;
        Match match = findMatch(input, data);
        boolean tierOk = match != null
                && TerminalDataComponents.isAdvanced(match.source()) == TerminalDataComponents.isAdvanced(match.destination());
        if (data != null) {
            if (match != null && tierOk) {
                LAST_SERVER_MATCH.set(match);
                return true;
            }
            LAST_SERVER_MATCH.remove();
            return false;
        }
        return tierOk;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.getContainerSize(), ItemStack.EMPTY);
        Match match = effectiveMatch(input);
        if (match != null) remaining.set(match.sourceSlot(), input.getItem(match.sourceSlot()).copy());
        return remaining;
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess access) {
        Match match = effectiveMatch(input);
        if (match == null || TerminalDataComponents.isAdvanced(match.source()) != TerminalDataComponents.isAdvanced(match.destination())) {
            return ItemStack.EMPTY;
        }
        UUID sourceId = TerminalDataComponents.getTerminalId(match.source());
        if (sourceId == null) return ItemStack.EMPTY;
        ItemStack result = match.source().copy();
        TerminalDataComponents.setTerminalId(result, UUID.randomUUID());
        CompoundTag tag = result.getTag();
        if (tag != null) tag.remove(TerminalDataComponents.TAG_CONTAINER);
        TerminalDataComponents.setCopySource(result, sourceId);
        return result;
    }

    private static Match effectiveMatch(CraftingContainer input) {
        Match cached = LAST_SERVER_MATCH.get();
        if (cached != null && cached.sourceSlot() < input.getContainerSize()
                && cached.destinationSlot() < input.getContainerSize()
                && Objects.equals(TerminalDataComponents.getTerminalId(cached.source()),
                        TerminalDataComponents.getTerminalId(input.getItem(cached.sourceSlot())))
                && Objects.equals(TerminalDataComponents.getTerminalId(cached.destination()),
                        TerminalDataComponents.getTerminalId(input.getItem(cached.destinationSlot())))) {
            return cached;
        }
        return findMatch(input, null);
    }

    @Override public boolean isSpecial() { return true; }

    private static Match findMatch(CraftingContainer input, TerminalSavedData data) {
        int sourceSlot = -1;
        int destinationSlot = -1;
        ItemStack source = ItemStack.EMPTY;
        ItemStack destination = ItemStack.EMPTY;
        int occupied = 0;
        for (int slot = 0; slot < input.getContainerSize(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty()) continue;
            occupied++;
            if (!stack.is(SimplestoragemanagerModItems.STORAGE_MANAGER.get())) return null;
            if (TerminalDataComponents.getCopySource(stack) != null) return null;
            UUID id = TerminalDataComponents.getTerminalId(stack);
            boolean sourceCandidate;
            boolean destinationCandidate;
            if (data != null) {
                // Server: source has copyable saved data; destination has none (its id may
                // already exist if it was opened once, but then its saved data is empty).
                sourceCandidate = id != null && data.hasCopyableTerminalData(id);
                destinationCandidate = id == null || data.isTerminalDataEmpty(id);
            } else {
                // Client prediction fallback: source has an id, destination does not.
                sourceCandidate = id != null;
                destinationCandidate = id == null;
            }
            if (sourceCandidate && sourceSlot < 0) {
                sourceSlot = slot;
                source = stack;
            } else if (destinationCandidate && destinationSlot < 0) {
                destinationSlot = slot;
                destination = stack;
            } else return null;
        }
        return occupied == 2 && sourceSlot >= 0 && destinationSlot >= 0
                ? new Match(sourceSlot, destinationSlot, source, destination) : null;
    }

    private record Match(int sourceSlot, int destinationSlot, ItemStack source, ItemStack destination) {}

    public static final class StorageManagerCopyRecipeSerializer implements RecipeSerializer<StorageManagerCopyRecipe> {
        public static final StorageManagerCopyRecipeSerializer INSTANCE = new StorageManagerCopyRecipeSerializer();
        private StorageManagerCopyRecipeSerializer() {}
        @Override public StorageManagerCopyRecipe fromJson(ResourceLocation id, JsonObject json) {
            String group = GsonHelper.getAsString(json, "group", "");
            CraftingBookCategory category = CraftingBookCategory.CODEC.byName(
                    GsonHelper.getAsString(json, "category", null), CraftingBookCategory.MISC);
            JsonArray ingredientArray = GsonHelper.getAsJsonArray(json, "ingredients");
            NonNullList<Ingredient> ingredients = NonNullList.create();
            for (JsonElement element : ingredientArray) {
                ingredients.add(Ingredient.fromJson(element, false));
            }
            return new StorageManagerCopyRecipe(id, group, category, ingredients,
                    GsonHelper.getAsBoolean(json, "show_notification", true));
        }
        @Override public StorageManagerCopyRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            String group = buffer.readUtf();
            CraftingBookCategory category = buffer.readEnum(CraftingBookCategory.class);
            int count = buffer.readVarInt();
            NonNullList<Ingredient> ingredients = NonNullList.withSize(count, Ingredient.EMPTY);
            for (int i = 0; i < count; i++) {
                ingredients.set(i, Ingredient.fromNetwork(buffer));
            }
            return new StorageManagerCopyRecipe(id, group, category, ingredients, buffer.readBoolean());
        }
        @Override public void toNetwork(FriendlyByteBuf buffer, StorageManagerCopyRecipe recipe) {
            buffer.writeUtf(recipe.group);
            buffer.writeEnum(recipe.category);
            buffer.writeVarInt(recipe.ingredients.size());
            for (Ingredient ingredient : recipe.ingredients) {
                ingredient.toNetwork(buffer);
            }
            buffer.writeBoolean(recipe.showNotification);
        }
    }
}
