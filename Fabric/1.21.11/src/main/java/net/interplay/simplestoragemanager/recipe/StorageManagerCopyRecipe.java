package net.interplay.simplestoragemanager.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;
import net.interplay.simplestoragemanager.data.TerminalDataComponents;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.interplay.simplestoragemanager.world.TerminalSavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Shapeless recipe that clones persistent settings from a configured terminal into a blank one. */
public class StorageManagerCopyRecipe implements CraftingRecipe {
    private final List<Ingredient> ingredients;
    private final String group;
    private final CraftingBookCategory category;
    private final boolean showNotification;

    public StorageManagerCopyRecipe(String group, CraftingBookCategory category,
                                    List<Ingredient> ingredients, boolean showNotification) {
        this.group = group;
        this.category = category;
        this.ingredients = ingredients;
        this.showNotification = showNotification;
    }

    @Override public RecipeSerializer<? extends CraftingRecipe> getSerializer() {
        return StorageManagerCopyRecipeSerializer.INSTANCE;
    }
    @Override public RecipeType<CraftingRecipe> getType() { return RecipeType.CRAFTING; }
    @Override public String group() { return group; }
    @Override public CraftingBookCategory category() { return category; }
    @Override public boolean showNotification() { return showNotification; }
    @Override public PlacementInfo placementInfo() {
        return PlacementInfo.createFromOptionals(ingredients.stream().map(Optional::of).toList());
    }
    public ItemStack getResultItem(HolderLookup.Provider provider) { return new ItemStack(SimplestoragemanagerModItems.STORAGE_MANAGER); }
    public List<Optional<Ingredient>> getIngredients() { return ingredients.stream().map(Optional::of).toList(); }

    // Server-side matches() classification, reused by assemble()/getRemainingItems() which
    // receive no Level. Both are called back-to-back by the crafting menus on the same thread.
    private static final ThreadLocal<Match> LAST_SERVER_MATCH = new ThreadLocal<>();

    @Override
    public boolean matches(CraftingInput input, Level level) {
        // 1.21.x compacts CraftingInput to the smallest rectangle holding the items, so two
        // terminals in the same row/column produce a 2x1 or 1x2 input (size 2 or 3). Only an
        // input smaller than the two required stacks can be rejected here - never a position.
        if (input.size() < 2) {
            LAST_SERVER_MATCH.remove();
            return false;
        }
        TerminalSavedData data = level instanceof ServerLevel serverLevel ? TerminalSavedData.get(serverLevel) : null;
        Match match = findMatch(input, data);
        boolean tierOk = match != null && sameTier(match.source(), match.destination());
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
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        Match match = effectiveMatch(input);
        if (match != null) remaining.set(match.sourceSlot(), input.getItem(match.sourceSlot()).copy());
        return remaining;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider provider) {
        Match match = effectiveMatch(input);
        if (match == null || !sameTier(match.source(), match.destination())) return ItemStack.EMPTY;
        UUID sourceId = match.source().get(TerminalDataComponents.TERMINAL_ID);
        if (sourceId == null) return ItemStack.EMPTY;
        ItemStack result = match.source().copy();
        result.set(TerminalDataComponents.TERMINAL_ID, UUID.randomUUID());
        result.set(TerminalDataComponents.COPY_SOURCE_ID, sourceId);
        result.set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        return result;
    }

    private static Match effectiveMatch(CraftingInput input) {
        Match cached = LAST_SERVER_MATCH.get();
        if (cached != null && cached.sourceSlot() < input.size() && cached.destinationSlot() < input.size()
                && Objects.equals(cached.source().get(TerminalDataComponents.TERMINAL_ID),
                        input.getItem(cached.sourceSlot()).get(TerminalDataComponents.TERMINAL_ID))
                && Objects.equals(cached.destination().get(TerminalDataComponents.TERMINAL_ID),
                        input.getItem(cached.destinationSlot()).get(TerminalDataComponents.TERMINAL_ID))) {
            return cached;
        }
        return findMatch(input, null);
    }

    @Override public boolean isSpecial() { return true; }

    /**
     * Display da receita para o livro de receitas e para os visualizadores (JEI/REI),
     * igual ao da receita de upgrade: sem este override a receita custom/{@code isSpecial()}
     * não aparece no JEI/REI, porque desde o 1.21.2 o cliente só recebe os
     * {@link RecipeDisplay} sincronizados.
     */
    @Override
    public List<RecipeDisplay> display() {
        return List.of(new ShapelessCraftingRecipeDisplay(
                this.ingredients.stream().map(Ingredient::display).toList(),
                new SlotDisplay.ItemStackSlotDisplay(
                        new ItemStack(SimplestoragemanagerModItems.STORAGE_MANAGER)),
                new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)));
    }

    private static Match findMatch(CraftingInput input, TerminalSavedData data) {
        int sourceSlot = -1;
        int destinationSlot = -1;
        ItemStack source = ItemStack.EMPTY;
        ItemStack destination = ItemStack.EMPTY;
        int occupied = 0;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty()) continue;
            occupied++;
            if (!stack.is(SimplestoragemanagerModItems.STORAGE_MANAGER)) return null;
            if (stack.get(TerminalDataComponents.COPY_SOURCE_ID) != null) return null;
            UUID id = stack.get(TerminalDataComponents.TERMINAL_ID);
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

    private static boolean sameTier(ItemStack source, ItemStack destination) {
        return Boolean.TRUE.equals(source.get(TerminalDataComponents.TERMINAL_ADVANCED))
                == Boolean.TRUE.equals(destination.get(TerminalDataComponents.TERMINAL_ADVANCED));
    }

    private record Match(int sourceSlot, int destinationSlot, ItemStack source, ItemStack destination) {}

    public static final class StorageManagerCopyRecipeSerializer implements RecipeSerializer<StorageManagerCopyRecipe> {
        public static final StorageManagerCopyRecipeSerializer INSTANCE = new StorageManagerCopyRecipeSerializer();
        private StorageManagerCopyRecipeSerializer() {}
        private static final MapCodec<StorageManagerCopyRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(recipe -> recipe.group),
                CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(recipe -> recipe.category),
                Ingredient.CODEC.listOf(1, 9).fieldOf("ingredients").forGetter(recipe -> recipe.ingredients),
                Codec.BOOL.optionalFieldOf("show_notification", true).forGetter(recipe -> recipe.showNotification)
        ).apply(instance, StorageManagerCopyRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, StorageManagerCopyRecipe> STREAM_CODEC = StreamCodec.of(
                StorageManagerCopyRecipeSerializer::toNetwork, StorageManagerCopyRecipeSerializer::fromNetwork);
        @Override public MapCodec<StorageManagerCopyRecipe> codec() { return CODEC; }
        @SuppressWarnings("deprecation")
        @Override public StreamCodec<RegistryFriendlyByteBuf, StorageManagerCopyRecipe> streamCodec() { return STREAM_CODEC; }
        private static StorageManagerCopyRecipe fromNetwork(RegistryFriendlyByteBuf buffer) {
            String group = buffer.readUtf();
            CraftingBookCategory category = buffer.readEnum(CraftingBookCategory.class);
            int count = buffer.readVarInt();
            List<Ingredient> ingredients = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                ingredients.add(Ingredient.CONTENTS_STREAM_CODEC.decode(buffer));
            }
            return new StorageManagerCopyRecipe(group, category, ingredients, buffer.readBoolean());
        }
        private static void toNetwork(RegistryFriendlyByteBuf buffer, StorageManagerCopyRecipe recipe) {
            buffer.writeUtf(recipe.group);
            buffer.writeEnum(recipe.category);
            buffer.writeVarInt(recipe.ingredients.size());
            for (Ingredient ingredient : recipe.ingredients) {
                Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, ingredient);
            }
            buffer.writeBoolean(recipe.showNotification);
        }
    }
}
