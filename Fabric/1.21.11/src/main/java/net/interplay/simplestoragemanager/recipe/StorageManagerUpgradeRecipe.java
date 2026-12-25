package net.interplay.simplestoragemanager.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;

import net.interplay.simplestoragemanager.data.TerminalDataComponents;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;

/**
 * Upgrade recipe: converts a basic Storage Manager (center slot) into an Advanced Storage Manager.
 * All components from the basic terminal are preserved on the result. Only a basic (non-advanced)
 * terminal is accepted.
 */
public class StorageManagerUpgradeRecipe implements CraftingRecipe {
    private static final int TERMINAL_SLOT = 4;

    public final ShapedRecipePattern pattern;
    private final String group;
    private final CraftingBookCategory category;
    private final boolean showNotification;

    public StorageManagerUpgradeRecipe(String group, CraftingBookCategory category,
                                       ShapedRecipePattern pattern, boolean showNotification) {
        this.group = group;
        this.category = category;
        this.pattern = pattern;
        this.showNotification = showNotification;
    }

    @Override
    public RecipeSerializer<? extends CraftingRecipe> getSerializer() {
        return StorageManagerUpgradeRecipeSerializer.INSTANCE;
    }

    /** Crafting recipes use the vanilla crafting type by default. */
    public RecipeType<CraftingRecipe> getType() {
        return RecipeType.CRAFTING;
    }

    @Override
    public String group() {
        return this.group;
    }

    @Override
    public net.minecraft.world.item.crafting.PlacementInfo placementInfo() {
        return net.minecraft.world.item.crafting.PlacementInfo.createFromOptionals(this.pattern.ingredients());
    }

    @Override
    public CraftingBookCategory category() {
        return this.category;
    }

    /** Kept for callers that need the displayed result stack. */
    public ItemStack getResultItem(HolderLookup.Provider provider) {
        ItemStack result = new ItemStack(SimplestoragemanagerModItems.STORAGE_MANAGER);
        result.set(TerminalDataComponents.TERMINAL_ADVANCED, true);
        return result;
    }

    /** Ingredient optionals are exposed through placementInfo() in Minecraft 1.21.8. */
    public java.util.List<java.util.Optional<Ingredient>> getIngredients() {
        return this.pattern.ingredients();
    }

    @Override
    public boolean showNotification() {
        return this.showNotification;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (!this.pattern.matches(input)) return false;
        return isBasicTerminal(input.getItem(TERMINAL_SLOT));
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider provider) {
        ItemStack terminal = input.getItem(TERMINAL_SLOT);
        if (!isBasicTerminal(terminal)) return ItemStack.EMPTY;
        ItemStack result = terminal.copy();
        result.set(TerminalDataComponents.TERMINAL_ADVANCED, true);
        return result;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    /**
     * Display da receita para o livro de receitas e para os visualizadores (JEI/REI).
     * Desde o 1.21.2 o cliente não recebe as receitas em si, só os {@link RecipeDisplay}
     * sincronizados; sem este override a receita de upgrade (custom e {@code isSpecial()})
     * não aparece no JEI/REI ao apertar U sobre o Storage Manager. No NeoForge as receitas
     * são sincronizadas inteiras para o cliente e a extensão/filler enxerga o RecipeHolder,
     * por isso lá este método não era necessário.
     */
    @Override
    public java.util.List<RecipeDisplay> display() {
        ItemStack result = new ItemStack(SimplestoragemanagerModItems.STORAGE_MANAGER);
        result.set(TerminalDataComponents.TERMINAL_ADVANCED, true);
        return java.util.List.of(new ShapedCraftingRecipeDisplay(
                this.pattern.width(),
                this.pattern.height(),
                this.pattern.ingredients().stream()
                        .map(ingredient -> ingredient.map(Ingredient::display)
                                .orElse(SlotDisplay.Empty.INSTANCE))
                        .toList(),
                new SlotDisplay.ItemStackSlotDisplay(result),
                new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)));
    }

    private static boolean isBasicTerminal(ItemStack stack) {
        return stack.is(SimplestoragemanagerModItems.STORAGE_MANAGER)
                && !Boolean.TRUE.equals(stack.get(TerminalDataComponents.TERMINAL_ADVANCED));
    }

    public static final class StorageManagerUpgradeRecipeSerializer
            implements RecipeSerializer<StorageManagerUpgradeRecipe> {
        public static final StorageManagerUpgradeRecipeSerializer INSTANCE =
                new StorageManagerUpgradeRecipeSerializer();

        private StorageManagerUpgradeRecipeSerializer() {}

        private static final MapCodec<StorageManagerUpgradeRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(recipe -> recipe.group),
                CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(recipe -> recipe.category),
                ShapedRecipePattern.MAP_CODEC.forGetter(recipe -> recipe.pattern),
                Codec.BOOL.optionalFieldOf("show_notification", true).forGetter(recipe -> recipe.showNotification)
        ).apply(instance, StorageManagerUpgradeRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, StorageManagerUpgradeRecipe> STREAM_CODEC = StreamCodec.of(
                StorageManagerUpgradeRecipeSerializer::toNetwork,
                StorageManagerUpgradeRecipeSerializer::fromNetwork
        );

        @Override
        public MapCodec<StorageManagerUpgradeRecipe> codec() {
            return CODEC;
        }

        // Vanilla 1.21.8 marca streamCodec() como deprecated, mas ainda é o método obrigatório.
        @SuppressWarnings("deprecation")
        @Override
        public StreamCodec<RegistryFriendlyByteBuf, StorageManagerUpgradeRecipe> streamCodec() {
            return STREAM_CODEC;
        }

        private static StorageManagerUpgradeRecipe fromNetwork(RegistryFriendlyByteBuf buffer) {
            String group = buffer.readUtf();
            CraftingBookCategory category = buffer.readEnum(CraftingBookCategory.class);
            ShapedRecipePattern pattern = ShapedRecipePattern.STREAM_CODEC.decode(buffer);
            boolean showNotification = buffer.readBoolean();
            return new StorageManagerUpgradeRecipe(group, category, pattern, showNotification);
        }

        private static void toNetwork(RegistryFriendlyByteBuf buffer, StorageManagerUpgradeRecipe recipe) {
            buffer.writeUtf(recipe.group);
            buffer.writeEnum(recipe.category);
            ShapedRecipePattern.STREAM_CODEC.encode(buffer, recipe.pattern);
            buffer.writeBoolean(recipe.showNotification);
        }
    }
}
