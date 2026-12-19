package net.interplay.simplestoragemanager.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Minecraft 1.20.1 has no DataComponents. The three values previously stored as data
 * components are kept in the ItemStack tag, with the same semantics (identity, advanced
 * mode and dimension selection). The three upgrade slots live in a nested container tag.
 */
public final class TerminalDataComponents {
    public static final String TAG_TERMINAL_ID = "SMSTerminalId";
    public static final String TAG_ADVANCED = "SMSAdvanced";
    public static final String TAG_DIMENSION_SELECTION = "SMSDimensions";
    public static final String TAG_CONTAINER = "SMSContainer";
    /** Temporary marker on a freshly copied terminal; consumed by the crafting result slot. */
    public static final String TAG_COPY_SOURCE = "SMSCopySource";

    private TerminalDataComponents() {
    }

    public static UUID getTerminalId(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.hasUUID(TAG_TERMINAL_ID)) return null;
        return tag.getUUID(TAG_TERMINAL_ID);
    }

    public static void setTerminalId(ItemStack stack, UUID id) {
        stack.getOrCreateTag().putUUID(TAG_TERMINAL_ID, id);
    }

    public static boolean isAdvanced(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_ADVANCED);
    }

    public static void setAdvanced(ItemStack stack, boolean advanced) {
        if (advanced) stack.getOrCreateTag().putBoolean(TAG_ADVANCED, true);
        else if (stack.getTag() != null) stack.getTag().remove(TAG_ADVANCED);
    }

    public static List<String> getDimensionSelection(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_DIMENSION_SELECTION, Tag.TAG_LIST)) return List.of();
        ListTag list = tag.getList(TAG_DIMENSION_SELECTION, Tag.TAG_STRING);
        List<String> result = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) result.add(list.getString(i));
        return result;
    }

    public static void setDimensionSelection(ItemStack stack, List<String> dimensions) {
        ListTag list = new ListTag();
        for (String dimension : dimensions) list.add(StringTag.valueOf(dimension));
        stack.getOrCreateTag().put(TAG_DIMENSION_SELECTION, list);
    }

    public static UUID getCopySource(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.hasUUID(TAG_COPY_SOURCE) ? tag.getUUID(TAG_COPY_SOURCE) : null;
    }

    public static void setCopySource(ItemStack stack, UUID sourceId) {
        stack.getOrCreateTag().putUUID(TAG_COPY_SOURCE, sourceId);
    }

    public static void clearCopySource(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null) tag.remove(TAG_COPY_SOURCE);
    }

    /** Returns (and creates, if needed) the compound holding the three upgrade stacks. */
    public static CompoundTag containerTag(ItemStack stack) {
        CompoundTag root = stack.getOrCreateTag();
        if (!root.contains(TAG_CONTAINER, Tag.TAG_COMPOUND)) {
            root.put(TAG_CONTAINER, new CompoundTag());
        }
        return root.getCompound(TAG_CONTAINER);
    }
}
