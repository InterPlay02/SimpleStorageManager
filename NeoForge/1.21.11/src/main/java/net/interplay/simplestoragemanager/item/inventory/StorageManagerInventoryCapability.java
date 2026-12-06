package net.interplay.simplestoragemanager.item.inventory;

import net.neoforged.neoforge.items.ComponentItemHandler;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.common.MutableDataComponentHolder;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemAccessItemHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.component.DataComponents;

import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;

import javax.annotation.Nonnull;

/** Stores the terminal's three upgrade slots in its ItemStack container component. */
@EventBusSubscriber
public class StorageManagerInventoryCapability extends ComponentItemHandler {
	@SubscribeEvent
	public static void onItemDropped(ItemTossEvent event) {
		if (event.getEntity().getItem().getItem() == SimplestoragemanagerModItems.STORAGE_MANAGER.get()) {
			Player player = event.getPlayer();
			if (player.containerMenu instanceof StorageManagerGUIMenu)
				player.closeContainer();
		}
	}

	public StorageManagerInventoryCapability(MutableDataComponentHolder parent) {
		super(parent, DataComponents.CONTAINER, 3);
	}

	@Override
	public int getSlotLimit(int slot) {
		return 1;
	}

	@Override
	public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
		return stack.getItem() != SimplestoragemanagerModItems.STORAGE_MANAGER.get();
	}

	@Override
	public ItemStack getStackInSlot(int slot) {
		return super.getStackInSlot(slot).copy();
	}

	/** Automation-facing view of the same three container slots using the 1.21.11 transfer API. */
	public static final class ItemCapabilityHandler extends ItemAccessItemHandler {
		public ItemCapabilityHandler(ItemAccess access) {
			super(access, DataComponents.CONTAINER, 3);
		}

		@Override
		protected int getCapacity(int index, ItemResource resource) {
			return 1;
		}

		@Override
		public boolean isValid(int index, ItemResource resource) {
			return super.isValid(index, resource)
					&& !resource.is(SimplestoragemanagerModItems.STORAGE_MANAGER.get());
		}
	}
}
