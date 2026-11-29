package net.interplay.simplestoragemanager.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Equivalent of the 1.21 ShapedRecipePattern for Minecraft 1.20.1, where that class does
 * not exist. Keeps the same JSON shape and the same matching semantics.
 */
public final class ShapedRecipePattern {
    private static final int MAX_WIDTH = 3;
    private static final int MAX_HEIGHT = 3;

    private final int width;
    private final int height;
    private final NonNullList<Ingredient> ingredients;

    public ShapedRecipePattern(int width, int height, NonNullList<Ingredient> ingredients) {
        this.width = width;
        this.height = height;
        this.ingredients = ingredients;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public NonNullList<Ingredient> ingredients() {
        return ingredients;
    }

    public boolean matches(CraftingContainer input) {
        for (int i = 0; i < input.getWidth(); i++) {
            for (int j = 0; j < input.getHeight(); j++) {
                int x = i;
                int y = j;
                Ingredient ingredient = Ingredient.EMPTY;
                if (x >= 0 && y >= 0 && x < width && y < height) {
                    ingredient = ingredients.get(x + y * width);
                }
                if (!ingredient.test(input.getItem(i + j * input.getWidth()))) return false;
            }
        }
        return true;
    }

    public static ShapedRecipePattern fromJson(JsonObject json) {
        Map<String, Ingredient> key = new HashMap<>();
        JsonObject keyObject = GsonHelper.getAsJsonObject(json, "key");
        for (Map.Entry<String, JsonElement> entry : keyObject.entrySet()) {
            if (entry.getKey().length() != 1) {
                throw new JsonSyntaxException("Invalid key entry: '" + entry.getKey() + "' is an invalid symbol");
            }
            if (" ".equals(entry.getKey())) {
                throw new JsonSyntaxException("Invalid key entry: ' ' is a reserved symbol.");
            }
            key.put(entry.getKey(), Ingredient.fromJson(entry.getValue(), false));
        }
        key.put(" ", Ingredient.EMPTY);

        JsonArray patternArray = GsonHelper.getAsJsonArray(json, "pattern");
        String[] rows = new String[patternArray.size()];
        if (rows.length > MAX_HEIGHT || rows.length == 0) {
            throw new JsonSyntaxException("Invalid pattern: empty or too many rows");
        }
        for (int i = 0; i < rows.length; i++) {
            String row = GsonHelper.convertToString(patternArray.get(i), "pattern[" + i + "]");
            if (row.length() > MAX_WIDTH) throw new JsonSyntaxException("Invalid pattern: too many columns");
            if (i > 0 && rows[0].length() != row.length()) {
                throw new JsonSyntaxException("Invalid pattern: each row must be the same width");
            }
            rows[i] = row;
        }

        int w = rows[0].length();
        int h = rows.length;
        NonNullList<Ingredient> list = NonNullList.withSize(w * h, Ingredient.EMPTY);
        Set<String> unused = new HashSet<>(key.keySet());
        unused.remove(" ");
        for (int row = 0; row < h; row++) {
            for (int col = 0; col < w; col++) {
                String symbol = rows[row].substring(col, col + 1);
                Ingredient ingredient = key.get(symbol);
                if (ingredient == null) {
                    throw new JsonSyntaxException("Pattern references symbol '" + symbol
                            + "' but it's not defined in the key");
                }
                unused.remove(symbol);
                list.set(col + w * row, ingredient);
            }
        }
        if (!unused.isEmpty()) {
            throw new JsonSyntaxException("Key defines symbols that aren't used in pattern: " + unused);
        }
        return new ShapedRecipePattern(w, h, list);
    }

    public static void write(FriendlyByteBuf buffer, ShapedRecipePattern pattern) {
        buffer.writeVarInt(pattern.width);
        buffer.writeVarInt(pattern.height);
        for (Ingredient ingredient : pattern.ingredients) ingredient.toNetwork(buffer);
    }

    public static ShapedRecipePattern read(FriendlyByteBuf buffer) {
        int w = buffer.readVarInt();
        int h = buffer.readVarInt();
        NonNullList<Ingredient> list = NonNullList.withSize(w * h, Ingredient.EMPTY);
        for (int i = 0; i < list.size(); i++) list.set(i, Ingredient.fromNetwork(buffer));
        return new ShapedRecipePattern(w, h, list);
    }
}
