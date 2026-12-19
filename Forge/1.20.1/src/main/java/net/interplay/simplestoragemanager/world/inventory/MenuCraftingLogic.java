package net.interplay.simplestoragemanager.world.inventory;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.items.IItemHandler;

import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.access.InventoryAdapter;
import net.interplay.simplestoragemanager.data.TerminalConnection;
import net.interplay.simplestoragemanager.data.TerminalDataComponents;
import net.interplay.simplestoragemanager.world.TerminalSavedData;
import net.interplay.simplestoragemanager.recipe.StorageManagerCopyRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Crafting grid recipe resolution, item returns and shift-click transfer helpers. */
final class MenuCraftingLogic {
    private MenuCraftingLogic() {
    }

    static void slotsChanged(StorageManagerGUIMenu menu, Container container) {
        if (container != menu.craftingGrid || menu.world.isClientSide
                || !(menu.entity instanceof ServerPlayer player)) return;

        CraftingContainer input = menu.craftingGrid;
        ItemStack result = ItemStack.EMPTY;
        var recipe = input.isEmpty()
                ? java.util.Optional.<CraftingRecipe>empty()
                : menu.world.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, menu.world);
        if (recipe.isPresent()) {
            CraftingRecipe chosen = recipe.get();
            if (menu.craftingResult.setRecipeUsed(menu.world, player, chosen)) {
                result = chosen.assemble(input, menu.world.registryAccess());
            }
        } else {
            menu.craftingResult.setRecipeUsed((Recipe<?>) null);
        }
        menu.craftingResult.setItem(0, result);
    }

    static void returnCraftingItems(StorageManagerGUIMenu menu, Player player, boolean dropRemainder) {
        UUID id = menu.terminalId();
        List<TerminalConnection> connections = player instanceof ServerPlayer serverPlayer && id != null
                ? TerminalSavedData.get(serverPlayer.serverLevel()).connections(id) : List.of();
        boolean canReturnToConnections = connections.isEmpty()
                || player instanceof ServerPlayer serverPlayer && menu.canUseConnectedInventories(serverPlayer, false);
        boolean ownershipWarningSent = false;
        for (int slot = 0; slot < menu.craftingGrid.getContainerSize(); slot++) {
            ItemStack stack = menu.craftingGrid.removeItemNoUpdate(slot);
            if (stack.isEmpty()) continue;
            insertIntoPlayerInventory(menu, stack);
            if (!stack.isEmpty() && canReturnToConnections) {
                stack = insertIntoConnectedInventories(menu, stack, false);
            } else if (!stack.isEmpty() && !ownershipWarningSent
                    && player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendSystemMessage(Component.translatable("message.simplestoragemanager.terminal_not_owner"));
                ownershipWarningSent = true;
            }
            if (!stack.isEmpty() && dropRemainder) {
                player.drop(stack, false);
            } else if (!stack.isEmpty()) {
                menu.craftingGrid.setItem(slot, stack);
            }
        }
        menu.slotsChanged(menu.craftingGrid);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.getInventory().setChanged();
        }
    }

    static void insertIntoPlayerInventory(StorageManagerGUIMenu menu, ItemStack stack) {
        if (stack.isEmpty()) return;
        IItemHandler main = playerRangeHandler(menu, menu.mainInventoryStart, menu.hotbarStart, stack);
        MenuInsertionLogic.insertIntoDestinations(menu, stack, stack.getCount(),
                MenuInsertionLogic.destinationsFor(main, 0, main.getSlots(), null));
        IItemHandler hotbar = playerRangeHandler(menu, menu.hotbarStart, menu.hotbarStart + 9, stack);
        MenuInsertionLogic.insertIntoDestinations(menu, stack, stack.getCount(),
                MenuInsertionLogic.destinationsFor(hotbar, 0, hotbar.getSlots(), null));
    }

    private static ItemStack insertIntoConnectedInventories(StorageManagerGUIMenu menu, ItemStack stack) {
        return insertIntoConnectedInventories(menu, stack, true);
    }

    private static ItemStack insertIntoConnectedInventories(StorageManagerGUIMenu menu, ItemStack stack,
                                                            boolean notify) {
        if (!(menu.entity instanceof ServerPlayer player) || stack.isEmpty()) return stack;
        UUID id = menu.terminalId();
        if (id == null) return stack;
        List<TerminalConnection> connections = TerminalSavedData.get(player.serverLevel()).connections(id);
        if (connections.isEmpty() || !menu.canUseConnectedInventories(player, notify)) return stack;
        ItemStack itemType = stack.copyWithCount(1);
        MenuInsertionLogic.insertIntoRememberedOrigins(menu, stack, stack.getCount());
        List<StorageManagerGUIMenu.RemoteDestination> destinations = new ArrayList<>();
        for (TerminalConnection connection : connections) {
            InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, connection, true);
            if (resolution.status() != ConnectionStatus.AVAILABLE || resolution.adapter() == null) continue;
            IItemHandler handler = resolution.adapter().handler();
            destinations.addAll(MenuInsertionLogic.destinationsFor(handler, 0, handler.getSlots(), connection));
        }
        int inserted = MenuInsertionLogic.insertIntoDestinations(menu, stack, stack.getCount(), destinations);
        MenuTransferLogic.consumeMatchingOriginRecords(menu, player, id, itemType, inserted);
        return stack;
    }

    private static ItemStack insertIntoDisplayedConnections(StorageManagerGUIMenu menu, ItemStack stack) {
        if (!(menu.entity instanceof ServerPlayer player) || stack.isEmpty()
                || !menu.canUseConnectedInventories(player, true)) {
            return stack;
        }
        UUID id = menu.terminalId();
        ItemStack itemType = stack.copyWithCount(1);
        MenuInsertionLogic.insertIntoRememberedOrigins(menu, stack, stack.getCount());
        if (stack.isEmpty()) return ItemStack.EMPTY;

        List<StorageManagerGUIMenu.RemoteDestination> destinations = new ArrayList<>();
        for (StorageManagerGUIMenu.ServerSection section : menu.serverSections) {
            if (!section.searchResults().isEmpty()) {
                for (StorageManagerGUIMenu.SearchEntry entry : section.searchResults()) {
                    MenuInsertionLogic.addDisplayedDestination(menu, destinations, entry.connection(), entry.slot());
                }
                continue;
            }
            if (section.connection() == null) continue;
            InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, section.connection(), true);
            InventoryAdapter adapter = resolution.adapter();
            if (resolution.status() != ConnectionStatus.AVAILABLE || adapter == null) continue;
            for (int slot = 0; slot < Math.min(section.slotCount(), adapter.getSlots()); slot++) {
                destinations.add(new StorageManagerGUIMenu.RemoteDestination(adapter.handler(), slot, section.connection()));
            }
        }

        int inserted = MenuInsertionLogic.insertIntoDestinations(menu, stack, stack.getCount(), destinations);
        if (id != null) MenuTransferLogic.consumeMatchingOriginRecords(menu, player, id, itemType, inserted);
        return stack;
    }

    static ItemStack quickMoveStack(StorageManagerGUIMenu menu, Player player, int index) {
        if (index >= menu.upgradeStart && index < menu.upgradeStart + 3) {
            return quickMoveUpgrade(menu, player, index);
        }
        if (index == menu.craftingResultIndex) {
            if (!menu.slots.get(index).hasItem()) return ItemStack.EMPTY;
            return quickMoveCraftingResult(menu, player);
        }
        if ((index >= menu.craftingGridStart && index < menu.craftingGridStart + 9)
                || (index >= menu.armorStart && index <= menu.offhandIndex)) {
            return quickMoveOutsideSlot(menu, player, index);
        }

        if (menu.isTerminalSlot(index) || index < menu.mainInventoryStart || index >= menu.hotbarStart + 9) {
            return ItemStack.EMPTY;
        }
        Slot source = menu.slots.get(index);
        if (!source.hasItem()) return ItemStack.EMPTY;
        ItemStack original = source.getItem().copy();
        ItemStack moving = original.copy();
        if (player instanceof ServerPlayer serverPlayer) {
            UUID id = menu.terminalId();
            if (id != null && !TerminalSavedData.get(serverPlayer.serverLevel()).connections(id).isEmpty()
                    && !menu.canUseConnectedInventories(serverPlayer, true)) {
                return ItemStack.EMPTY;
            }
        }
        moving = insertIntoDisplayedConnections(menu, moving);
        int moved = original.getCount() - moving.getCount();
        if (moved <= 0) return ItemStack.EMPTY;
        source.set(moving);
        source.onTake(player, original.copyWithCount(moved));
        menu.refreshServerView();
        return original.copyWithCount(moved);
    }

    private static ItemStack quickMoveUpgrade(StorageManagerGUIMenu menu, Player player, int index) {
        return quickMoveOutsideSlot(menu, player, index);
    }

    static ItemStack quickMoveOutsideSlot(StorageManagerGUIMenu menu, Player player, int index) {
        Slot source = menu.slots.get(index);
        if (!source.hasItem() || !source.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack original = source.getItem().copy();

        Slot destination = findPlayerSlot(menu, menu.mainInventoryStart, menu.hotbarStart, original);
        if (destination == null) {
            destination = findPlayerSlot(menu, menu.hotbarStart, menu.hotbarStart + 9, original);
        }
        if (destination != null) {
            ItemStack moved = source.remove(original.getCount());
            if (moved.isEmpty()) return ItemStack.EMPTY;
            ItemStack remainder = putInSlot(destination, moved);
            if (!remainder.isEmpty()) source.set(remainder);
            source.onTake(player, moved);
            menu.broadcastChanges();
            return remainder.isEmpty() ? moved : ItemStack.EMPTY;
        }

        if (!(player instanceof ServerPlayer serverPlayer)
                || !menu.canUseConnectedInventories(serverPlayer, true)) return ItemStack.EMPTY;
        StorageManagerGUIMenu.ConnectedDestination connected = findConnectedSlot(menu, serverPlayer, original);
        if (connected == null) return ItemStack.EMPTY;
        ItemStack moved = source.remove(original.getCount());
        if (moved.isEmpty()) return ItemStack.EMPTY;
        int inserted = MenuInsertionLogic.insertRemoteSlot(menu, connected.handler(), connected.slot(),
                moved, moved.getCount(), connected.connection());
        ItemStack remainder = moved;
        if (!remainder.isEmpty()) source.set(remainder);
        if (inserted <= 0) return ItemStack.EMPTY;
        source.onTake(player, original.copyWithCount(inserted));
        menu.broadcastChanges();
        menu.refreshServerView();
        return inserted == original.getCount() ? original : ItemStack.EMPTY;
    }

    private static Slot findPlayerSlot(StorageManagerGUIMenu menu, int start, int end, ItemStack stack) {
        for (int index = start; index < end; index++) {
            Slot candidate = menu.slots.get(index);
            if (menu.isTerminalSlot(candidate.index) || !candidate.mayPlace(stack)) continue;
            ItemStack present = candidate.getItem();
            boolean compatible = present.isEmpty() || ItemStack.isSameItemSameTags(present, stack);
            int currentCount = present.isEmpty() ? 0 : present.getCount();
            int limit = Math.min(stack.getMaxStackSize(), candidate.getMaxStackSize(stack));
            if (compatible && limit - currentCount >= stack.getCount()) return candidate;
        }
        return null;
    }

    static ItemStack putInSlot(Slot destination, ItemStack stack) {
        ItemStack present = destination.getItem();
        if (present.isEmpty()) {
            destination.set(stack.copy());
            return ItemStack.EMPTY;
        }
        if (!ItemStack.isSameItemSameTags(present, stack)) return stack;
        int limit = Math.min(stack.getMaxStackSize(), destination.getMaxStackSize(stack));
        int moved = Math.min(stack.getCount(), limit - present.getCount());
        if (moved <= 0) return stack;
        present.grow(moved);
        destination.setChanged();
        return stack.copyWithCount(stack.getCount() - moved);
    }

    private static StorageManagerGUIMenu.ConnectedDestination findConnectedSlot(StorageManagerGUIMenu menu,
                                                                                ServerPlayer player, ItemStack stack) {
        UUID id = menu.terminalId();
        if (id == null) return null;
        List<TerminalConnection> connections = TerminalSavedData.get(player.serverLevel()).connections(id);
        if (connections.isEmpty() || !menu.canUseConnectedInventories(player, true)) return null;
        for (TerminalConnection connection : connections) {
            if (!MenuInsertionLogic.filterAllowsInsertion(menu, connection, stack)) continue;
            InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, connection, true);
            if (resolution.status() != ConnectionStatus.AVAILABLE || resolution.adapter() == null) continue;
            IItemHandler handler = resolution.adapter().handler();
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                if (!handler.getStackInSlot(slot).isEmpty() || !handler.isItemValid(slot, stack)) continue;
                if (MenuInsertionLogic.simulateIntoDestinations(stack, stack.getCount(),
                        List.of(new StorageManagerGUIMenu.RemoteDestination(handler, slot, connection))) == stack.getCount()) {
                    return new StorageManagerGUIMenu.ConnectedDestination(handler, slot, connection);
                }
            }
        }
        return null;
    }

    static IItemHandler playerRangeHandler(StorageManagerGUIMenu menu, int start, int end, ItemStack limitItem) {
        List<Slot> targets = new ArrayList<>();
        for (int index = start; index < end; index++) {
            Slot target = menu.slots.get(index);
            if (!menu.isTerminalSlot(target.index)) targets.add(target);
        }
        return new IItemHandler() {
            @Override
            public int getSlots() {
                return targets.size();
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                return slot < 0 || slot >= targets.size() ? ItemStack.EMPTY : targets.get(slot).getItem();
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (slot < 0 || slot >= targets.size() || stack.isEmpty()) return stack;
                Slot target = targets.get(slot);
                if (!target.mayPlace(stack)) return stack;
                ItemStack existing = target.getItem();
                if (!existing.isEmpty() && !ItemStack.isSameItemSameTags(existing, stack)) return stack;
                int currentCount = existing.isEmpty() ? 0 : existing.getCount();
                int limit = Math.min(stack.getMaxStackSize(), target.getMaxStackSize(stack));
                int accepted = Math.min(stack.getCount(), Math.max(0, limit - currentCount));
                if (accepted <= 0) return stack;
                if (!simulate) {
                    if (existing.isEmpty()) target.set(stack.copyWithCount(accepted));
                    else {
                        existing.grow(accepted);
                        target.setChanged();
                    }
                }
                return accepted == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - accepted);
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return ItemStack.EMPTY;
            }

            @Override
            public int getSlotLimit(int slot) {
                return slot < 0 || slot >= targets.size()
                        ? 0 : Math.max(0, targets.get(slot).getMaxStackSize(limitItem));
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot >= 0 && slot < targets.size() && targets.get(slot).mayPlace(stack);
            }
        };
    }

    static ItemStack quickMoveCraftingResult(StorageManagerGUIMenu menu, Player player) {
        Slot resultSlot = menu.slots.get(menu.craftingResultIndex);
        CraftingRecipe initialRecipe = null;
        ItemStack initialResult = ItemStack.EMPTY;
        StorageManagerGUIMenu.ConnectedDestination previousRemote = null;
        int craftedCount = 0;
        while (resultSlot.hasItem()) {
            var recipe = menu.world.getRecipeManager().getRecipeFor(
                    RecipeType.CRAFTING, menu.craftingGrid, menu.world);
            if (recipe.isEmpty()) break;
            ItemStack output = resultSlot.getItem().copy();
            if (initialRecipe == null) {
                initialRecipe = recipe.get();
                initialResult = output.copy();
            } else if (!initialRecipe.getId().equals(recipe.get().getId())
                    || !ItemStack.matches(initialResult, output)) {
                break;
            }

            // Keep a marked copy for ResultSlot.onTake (which performs the one-shot
            // TerminalSavedData.copyTerminalData call), but strip the marker from every
            // stack that actually leaves the crafting grid.
            ItemStack markedOutput = output.copy();
            TerminalDataComponents.clearCopySource(output);
            TerminalDataComponents.clearCopySource(initialResult);

            StorageManagerGUIMenu.CraftingOutputInsertion insertion = insertCraftingOutput(menu, player, output, previousRemote);
            if (!insertion.inserted()) break;
            previousRemote = insertion.remoteDestination();

            List<ItemStack> gridBeforeCraft = new ArrayList<>(menu.craftingGrid.getContainerSize());
            for (int slot = 0; slot < menu.craftingGrid.getContainerSize(); slot++) {
                gridBeforeCraft.add(menu.craftingGrid.getItem(slot).copy());
            }
            resultSlot.onQuickCraft(ItemStack.EMPTY, output);
            resultSlot.setByPlayer(ItemStack.EMPTY);
            resultSlot.onTake(player, markedOutput);
            craftedCount += output.getCount();

            boolean gridChanged = false;
            for (int slot = 0; slot < menu.craftingGrid.getContainerSize(); slot++) {
                if (!ItemStack.matches(gridBeforeCraft.get(slot), menu.craftingGrid.getItem(slot))) {
                    gridChanged = true;
                    break;
                }
            }
            if (!gridChanged) break;
        }
        if (craftedCount == 0) return ItemStack.EMPTY;
        menu.broadcastChanges();
        menu.refreshServerView();
        return initialResult;
    }

    private static StorageManagerGUIMenu.CraftingOutputInsertion insertCraftingOutput(
            StorageManagerGUIMenu menu, Player player, ItemStack output,
            StorageManagerGUIMenu.ConnectedDestination previousRemote) {
        Slot destination = findPlayerSlot(menu, menu.mainInventoryStart, menu.hotbarStart, output);
        if (destination == null) {
            destination = findPlayerSlot(menu, menu.hotbarStart, menu.hotbarStart + 9, output);
        }
        if (destination != null) {
            putInSlot(destination, output);
            return new StorageManagerGUIMenu.CraftingOutputInsertion(true, previousRemote);
        }
        if (!(player instanceof ServerPlayer serverPlayer)
                || !menu.canUseConnectedInventories(serverPlayer, true)) {
            return new StorageManagerGUIMenu.CraftingOutputInsertion(false, previousRemote);
        }

        StorageManagerGUIMenu.ConnectedDestination connected = previousRemote != null
                && canInsertConnectedStack(menu, previousRemote, output)
                ? previousRemote : findConnectedSlot(menu, serverPlayer, output);
        if (connected == null) return new StorageManagerGUIMenu.CraftingOutputInsertion(false, previousRemote);
        ItemStack moving = output.copy();
        if (!MenuInsertionLogic.filterAllowsInsertion(menu, connected.connection(), moving)) {
            return new StorageManagerGUIMenu.CraftingOutputInsertion(false, previousRemote);
        }
        int inserted = MenuInsertionLogic.insertRemoteSlot(menu, connected.handler(), connected.slot(),
                moving, moving.getCount(), connected.connection());
        return new StorageManagerGUIMenu.CraftingOutputInsertion(inserted == output.getCount(), connected);
    }

    private static boolean canInsertConnectedStack(StorageManagerGUIMenu menu,
                                                   StorageManagerGUIMenu.ConnectedDestination destination,
                                                   ItemStack stack) {
        if (!MenuInsertionLogic.filterAllowsInsertion(menu, destination.connection(), stack)) return false;
        IItemHandler handler = destination.handler();
        if (destination.slot() >= handler.getSlots()) return false;
        ItemStack existing = handler.getStackInSlot(destination.slot());
        if (!existing.isEmpty() && !ItemStack.isSameItemSameTags(existing, stack)) return false;
        return MenuInsertionLogic.simulateIntoDestinations(stack, stack.getCount(),
                List.of(new StorageManagerGUIMenu.RemoteDestination(handler, destination.slot(),
                        destination.connection()))) == stack.getCount();
    }
}
