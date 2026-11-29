package net.interplay.simplestoragemanager.item.inventory;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.IItemHandler;

import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.data.TerminalDataComponents;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** Stores the terminal's three upgrade slots in its ItemStack NBT container tag. */
@Mod.EventBusSubscriber(modid = SimplestoragemanagerMod.MODID,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public class StorageManagerInventoryCapability implements ICapabilityProvider, IItemHandler {
    private static final int SLOT_COUNT = 3;

    private final ItemStack stack;
    private final LazyOptional<IItemHandler> holder = LazyOptional.of(() -> this);

    public StorageManagerInventoryCapability(ItemStack stack) {
        this.stack = stack;
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        return ForgeCapabilities.ITEM_HANDLER.orEmpty(cap, holder);
    }

    public void invalidate() {
        holder.invalidate();
    }

    @Override
    public int getSlots() {
        return SLOT_COUNT;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        if (slot < 0 || slot >= SLOT_COUNT) return ItemStack.EMPTY;
        CompoundTag container = TerminalDataComponents.containerTag(stack);
        String key = Integer.toString(slot);
        if (!container.contains(key, Tag.TAG_COMPOUND)) return ItemStack.EMPTY;
        return ItemStack.of(container.getCompound(key));
    }

    private void setStackInSlot(int slot, ItemStack value) {
        CompoundTag container = TerminalDataComponents.containerTag(stack);
        String key = Integer.toString(slot);
        if (value.isEmpty()) container.remove(key);
        else {
            CompoundTag tag = new CompoundTag();
            value.save(tag);
            container.put(key, tag);
        }
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stackToInsert, boolean simulate) {
        if (stackToInsert.isEmpty() || slot < 0 || slot >= SLOT_COUNT || !isItemValid(slot, stackToInsert)) {
            return stackToInsert;
        }
        ItemStack current = getStackInSlot(slot);
        if (!current.isEmpty()) return stackToInsert;
        if (!simulate) setStackInSlot(slot, stackToInsert.copy());
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0 || slot < 0 || slot >= SLOT_COUNT) return ItemStack.EMPTY;
        ItemStack current = getStackInSlot(slot);
        if (current.isEmpty()) return ItemStack.EMPTY;
        int taken = Math.min(amount, current.getCount());
        ItemStack result = current.copyWithCount(taken);
        if (!simulate) {
            if (taken >= current.getCount()) setStackInSlot(slot, ItemStack.EMPTY);
            else {
                ItemStack remaining = current.copy();
                remaining.shrink(taken);
                setStackInSlot(slot, remaining);
            }
        }
        return result;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    public boolean isItemValid(int slot, @Nonnull ItemStack value) {
        return value.getItem() != SimplestoragemanagerModItems.STORAGE_MANAGER.get();
    }

    @SubscribeEvent
    public static void onItemDropped(ItemTossEvent event) {
        if (event.getEntity().getItem().getItem() == SimplestoragemanagerModItems.STORAGE_MANAGER.get()) {
            Player player = event.getPlayer();
            if (player.containerMenu instanceof StorageManagerGUIMenu) player.closeContainer();
        }
    }
}
