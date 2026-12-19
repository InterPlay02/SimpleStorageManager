package net.interplay.simplestoragemanager.world.inventory;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.core.component.DataComponents;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;

import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.fml.ModList;
import net.interplay.simplestoragemanager.access.AccessRule;
import net.interplay.simplestoragemanager.config.SimplestoragemanagerConfig;
import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.access.InventoryAdapter;
import net.interplay.simplestoragemanager.access.MultiblockDiscovery;
import net.interplay.simplestoragemanager.data.TerminalConnection;
import net.interplay.simplestoragemanager.data.TerminalDataComponents;
import net.interplay.simplestoragemanager.recipe.StorageManagerCopyRecipe;
import net.interplay.simplestoragemanager.item.inventory.StorageManagerInventoryCapability;
import net.interplay.simplestoragemanager.logic.InventoryFilterLogic;
import net.interplay.simplestoragemanager.logic.InventoryOrganizerLogic;
import net.interplay.simplestoragemanager.logic.StorageSearch;
import net.interplay.simplestoragemanager.logic.TerminalInsertionRules;
import net.interplay.simplestoragemanager.logic.ShiftDragInsertionRules;
import net.interplay.simplestoragemanager.logic.ShiftDragPlanner;
import net.interplay.simplestoragemanager.logic.ManualInsertionRules;
import net.interplay.simplestoragemanager.logic.ManualExtractionRules;
import net.interplay.simplestoragemanager.logic.UpgradeSlotRules;
import net.interplay.simplestoragemanager.logic.UpgradeAccessRules;
import net.interplay.simplestoragemanager.logic.TerminalOwnershipRules;
import net.interplay.simplestoragemanager.integration.SophisticatedStorageManualClicks;
import net.interplay.simplestoragemanager.integration.StorageDrawersManualClicks;
import net.interplay.simplestoragemanager.network.TerminalNoticeDismissPayload;
import net.interplay.simplestoragemanager.network.TerminalRenamePayload;
import net.interplay.simplestoragemanager.network.TerminalStorageClickPayload;
import net.interplay.simplestoragemanager.network.TerminalConnectionStatusPayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;
import net.interplay.simplestoragemanager.network.TerminalViewRequestPayload;
import net.interplay.simplestoragemanager.network.TerminalFilterSavePayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewPayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewRequestPayload;
import net.interplay.simplestoragemanager.world.TerminalSavedData;
import net.interplay.simplestoragemanager.world.TerminalOriginMemory;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModMenus;
import net.interplay.simplestoragemanager.client.gui.TerminalScreenLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import static net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu.*;

/** Responsibilities extracted from {@link StorageManagerGUIMenu} (NeoForge 1.21.11 port). */
final class MenuCraftingLogic {
    private MenuCraftingLogic() { }

    static void slotsChanged(StorageManagerGUIMenu menu, Container container) {
        final CraftingContainer craftingGrid = menu.craftingGrid;
        final Player entity = menu.entity;
        final Level world = menu.world;

        if (container != craftingGrid || world.isClientSide() || !(entity instanceof ServerPlayer player)) return;

        CraftingInput input = craftingGrid.asCraftInput();
        ItemStack result = ItemStack.EMPTY;
        var recipe = input.isEmpty()
                ? java.util.Optional.<RecipeHolder<CraftingRecipe>>empty()
                : world.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, world);
        if (recipe.isPresent()) {
            RecipeHolder<CraftingRecipe> holder = recipe.get();
            menu.craftingResult.setRecipeUsed(holder);
            ItemStack assembled = holder.value().assemble(input, world.registryAccess());
            if (assembled.isItemEnabled(world.enabledFeatures())) {
                result = assembled;
            }
        } else {
            menu.craftingResult.setRecipeUsed((RecipeHolder<?>) null);
        }
        menu.craftingResult.setItem(0, result);
    }

    static void returnCraftingItems(StorageManagerGUIMenu menu, Player player, boolean dropRemainder) {
        final CraftingContainer craftingGrid = menu.craftingGrid;
        UUID terminalId = menu.terminalId;
UUID id = menu.terminalId();
        List<TerminalConnection> connections = player instanceof ServerPlayer serverPlayer && id != null
                ? TerminalSavedData.get(serverPlayer.level()).connections(id) : List.of();
        boolean canReturnToConnections = connections.isEmpty()
                || player instanceof ServerPlayer serverPlayer && menu.canUseConnectedInventories(serverPlayer, false);
        boolean ownershipWarningSent = false;
        for (int slot = 0; slot < craftingGrid.getContainerSize(); slot++) {
            ItemStack stack = craftingGrid.removeItemNoUpdate(slot);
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
                craftingGrid.setItem(slot, stack);
            }
        }
        slotsChanged(menu, craftingGrid);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.getInventory().setChanged();
        }
    }

    static void insertIntoPlayerInventory(StorageManagerGUIMenu menu, ItemStack stack) {
        final int hotbarStart = menu.hotbarStart;
        final int mainInventoryStart = menu.mainInventoryStart;
if (stack.isEmpty()) return;
        IItemHandler main = playerRangeHandler(menu, mainInventoryStart, hotbarStart, stack);
        MenuInsertionLogic.insertIntoDestinations(menu, stack, stack.getCount(),
                MenuInsertionLogic.destinationsFor(menu, main, 0, main.getSlots(), null));
        IItemHandler hotbar = playerRangeHandler(menu, hotbarStart, hotbarStart + 9, stack);
        MenuInsertionLogic.insertIntoDestinations(menu, stack, stack.getCount(),
                MenuInsertionLogic.destinationsFor(menu, hotbar, 0, hotbar.getSlots(), null));
    }

    static ItemStack insertIntoConnectedInventories(StorageManagerGUIMenu menu, ItemStack stack) {
return insertIntoConnectedInventories(menu, stack, true);
    }

    static ItemStack insertIntoConnectedInventories(StorageManagerGUIMenu menu, ItemStack stack, boolean notify) {
        final Player entity = menu.entity;
        UUID terminalId = menu.terminalId;
if (!(entity instanceof ServerPlayer player) || stack.isEmpty()) return stack;
        UUID id = menu.terminalId();
        if (id == null) return stack;
        List<TerminalConnection> connections = TerminalSavedData.get(player.level()).connections(id);
        if (connections.isEmpty() || !menu.canUseConnectedInventories(player, notify)) return stack;
        ItemStack itemType = stack.copyWithCount(1);
        MenuInsertionLogic.insertIntoRememberedOrigins(menu, stack, stack.getCount());
        List<RemoteDestination> destinations = new ArrayList<>();
        for (TerminalConnection connection : connections) {
            InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, connection, true);
            if (resolution.status() != ConnectionStatus.AVAILABLE || resolution.adapter() == null) continue;
            IItemHandler handler = resolution.adapter().handler();
            destinations.addAll(MenuInsertionLogic.destinationsFor(menu, handler, 0, handler.getSlots(), connection));
        }
        int inserted = MenuInsertionLogic.insertIntoDestinations(menu, stack, stack.getCount(), destinations);
        MenuTransferLogic.consumeMatchingOriginRecords(menu, player, id, itemType, inserted);
        return stack;
    }

    static ItemStack insertIntoDisplayedConnections(StorageManagerGUIMenu menu, ItemStack stack) {
        final Player entity = menu.entity;
        List<ServerSection> serverSections = menu.serverSections;
        UUID terminalId = menu.terminalId;
if (!(entity instanceof ServerPlayer player) || stack.isEmpty() || !menu.canUseConnectedInventories(player, true)) {
            return stack;
        }
        UUID id = menu.terminalId();
        ItemStack itemType = stack.copyWithCount(1);
        MenuInsertionLogic.insertIntoRememberedOrigins(menu, stack, stack.getCount());
        if (stack.isEmpty()) return ItemStack.EMPTY;

        List<RemoteDestination> destinations = new ArrayList<>();
        for (ServerSection section : serverSections) {
            if (!section.searchResults().isEmpty()) {
                for (SearchEntry entry : section.searchResults()) {
                    menu.addDisplayedDestination(destinations, entry.connection(), entry.slot());
                }
                continue;
            }
            if (section.connection() == null) continue;
            InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, section.connection(), true);
            InventoryAdapter adapter = resolution.adapter();
            if (resolution.status() != ConnectionStatus.AVAILABLE || adapter == null) continue;
            for (int slot = 0; slot < Math.min(section.slotCount(), adapter.getSlots()); slot++) {
                destinations.add(new RemoteDestination(adapter.handler(), slot, section.connection()));
            }
        }

        int inserted = MenuInsertionLogic.insertIntoDestinations(menu, stack, stack.getCount(), destinations);
        if (id != null) MenuTransferLogic.consumeMatchingOriginRecords(menu, player, id, itemType, inserted);
        return stack;
    }

    static ItemStack quickMoveCraftingResult(StorageManagerGUIMenu menu, Player player) {
        final CraftingContainer craftingGrid = menu.craftingGrid;
        final int craftingResultIndex = menu.craftingResultIndex;
        final Level world = menu.world;
Slot resultSlot = menu.slots.get(craftingResultIndex);
        RecipeHolder<CraftingRecipe> initialRecipe = null;
        ItemStack initialResult = ItemStack.EMPTY;
        ConnectedDestination previousRemote = null;
        int craftedCount = 0;
        while (resultSlot.hasItem()) {
            var recipe = world.getServer().getRecipeManager().getRecipeFor(
                    RecipeType.CRAFTING, craftingGrid.asCraftInput(), world);
            if (recipe.isEmpty()) break;
            ItemStack output = resultSlot.getItem().copy();
            ItemStack markedOutput = output.copy();
            output.remove(TerminalDataComponents.COPY_SOURCE_ID.get());
            if (initialRecipe == null) {
                initialRecipe = recipe.get();
                initialResult = output.copy();
            } else if (!initialRecipe.id().equals(recipe.get().id())
                    || !ItemStack.matches(initialResult, output)) {
                break;
            }

            CraftingOutputInsertion insertion = insertCraftingOutput(menu, player, output, previousRemote);
            if (!insertion.inserted()) break;
            previousRemote = insertion.remoteDestination();
            menu.handleCopiedTerminal(markedOutput);

            List<ItemStack> gridBeforeCraft = new ArrayList<>(craftingGrid.getContainerSize());
            for (int slot = 0; slot < craftingGrid.getContainerSize(); slot++) {
                gridBeforeCraft.add(craftingGrid.getItem(slot).copy());
            }
            resultSlot.onQuickCraft(ItemStack.EMPTY, output);
            resultSlot.setByPlayer(ItemStack.EMPTY);
            resultSlot.onTake(player, ItemStack.EMPTY);
            craftedCount += output.getCount();

            boolean gridChanged = false;
            for (int slot = 0; slot < craftingGrid.getContainerSize(); slot++) {
                if (!ItemStack.matches(gridBeforeCraft.get(slot), craftingGrid.getItem(slot))) {
                    gridChanged = true;
                    break;
                }
            }
            if (!gridChanged) break;
        }
        if (craftedCount == 0) return ItemStack.EMPTY;
        menu.broadcastChanges();
        MenuConnectionLogic.refreshServerView(menu);
        return initialResult;
    }

    static boolean canInsertConnectedStack(StorageManagerGUIMenu menu, ConnectedDestination destination, ItemStack stack) {
if (!MenuInsertionLogic.filterAllowsInsertion(menu, destination.connection(), stack)) return false;
        IItemHandler handler = destination.handler();
        if (destination.slot() >= handler.getSlots()) return false;
        ItemStack existing = handler.getStackInSlot(destination.slot());
        if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, stack)) return false;
        return MenuInsertionLogic.simulateIntoDestinations(menu, stack, stack.getCount(),
                List.of(new RemoteDestination(handler, destination.slot(), destination.connection()))) == stack.getCount();
    }

    static ItemStack quickMoveStack(StorageManagerGUIMenu menu, Player player, int index) {
        final int armorStart = menu.armorStart;
        final int craftingGridStart = menu.craftingGridStart;
        final int craftingResultIndex = menu.craftingResultIndex;
        final int hotbarStart = menu.hotbarStart;
        final int mainInventoryStart = menu.mainInventoryStart;
        final int offhandIndex = menu.offhandIndex;
        UUID terminalId = menu.terminalId;
        final int upgradeStart = menu.upgradeStart;
if (index >= upgradeStart && index < upgradeStart + 3) {
            return quickMoveUpgrade(menu, player, index);
        }
        if (index == craftingResultIndex) {
            if (!menu.slots.get(index).hasItem()) return ItemStack.EMPTY;
            return quickMoveCraftingResult(menu, player);
        }
        if ((index >= craftingGridStart && index < craftingGridStart + 9)
                || (index >= armorStart && index <= offhandIndex)) {
            return quickMoveOutsideSlot(menu, player, index);
        }

        if (menu.isTerminalSlot(index) || index < mainInventoryStart || index >= hotbarStart + 9) {
            return ItemStack.EMPTY;
        }
        Slot source = menu.slots.get(index);
        if (!source.hasItem()) return ItemStack.EMPTY;
        ItemStack original = source.getItem().copy();
        ItemStack moving = original.copy();
        if (player instanceof ServerPlayer serverPlayer) {
            UUID id = menu.terminalId();
            if (id != null && !TerminalSavedData.get(serverPlayer.level()).connections(id).isEmpty()
                    && !menu.canUseConnectedInventories(serverPlayer, true)) {
                return ItemStack.EMPTY;
            }
        }
        moving = insertIntoDisplayedConnections(menu, moving);
        int moved = original.getCount() - moving.getCount();
        if (moved <= 0) return ItemStack.EMPTY;
        source.set(moving);
        source.onTake(player, original.copyWithCount(moved));
        MenuConnectionLogic.refreshServerView(menu);
        return original.copyWithCount(moved);
    }

    static ItemStack quickMoveUpgrade(StorageManagerGUIMenu menu, Player player, int index) {
return quickMoveOutsideSlot(menu, player, index);
    }

    static ItemStack quickMoveOutsideSlot(StorageManagerGUIMenu menu, Player player, int index) {
        final int hotbarStart = menu.hotbarStart;
        final int mainInventoryStart = menu.mainInventoryStart;
Slot source = menu.slots.get(index);
        if (!source.hasItem() || !source.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack original = source.getItem().copy();

        Slot destination = findPlayerSlot(menu, mainInventoryStart, hotbarStart, original);
        if (destination == null) {
            destination = findPlayerSlot(menu, hotbarStart, hotbarStart + 9, original);
        }
        if (destination != null) {
            ItemStack moved = source.remove(original.getCount());
            if (moved.isEmpty()) return ItemStack.EMPTY;
            ItemStack remainder = putInSlot(menu, destination, moved);
            if (!remainder.isEmpty()) source.set(remainder);
            source.onTake(player, moved);
            menu.broadcastChanges();
            return remainder.isEmpty() ? moved : ItemStack.EMPTY;
        }

        if (!(player instanceof ServerPlayer serverPlayer)
                || !menu.canUseConnectedInventories(serverPlayer, true)) return ItemStack.EMPTY;
        ConnectedDestination connected = findConnectedSlot(menu, serverPlayer, original);
        if (connected == null) return ItemStack.EMPTY;
        ItemStack moved = source.remove(original.getCount());
        if (moved.isEmpty()) return ItemStack.EMPTY;
        int inserted = MenuInsertionLogic.insertRemoteSlot(menu, connected.handler(), connected.slot(), moved, moved.getCount(),
                connected.connection());
        ItemStack remainder = moved;
        if (!remainder.isEmpty()) source.set(remainder);
        if (inserted <= 0) return ItemStack.EMPTY;
        source.onTake(player, original.copyWithCount(inserted));
        menu.broadcastChanges();
        MenuConnectionLogic.refreshServerView(menu);
        return inserted == original.getCount() ? original : ItemStack.EMPTY;
    }

    static Slot findPlayerSlot(StorageManagerGUIMenu menu, int start, int end, ItemStack stack) {
for (int index = start; index < end; index++) {
            Slot candidate = menu.slots.get(index);
            if (menu.isTerminalSlot(candidate.index) || !candidate.mayPlace(stack)) continue;
            ItemStack present = candidate.getItem();
            boolean compatible = present.isEmpty() || ItemStack.isSameItemSameComponents(present, stack);
            int currentCount = present.isEmpty() ? 0 : present.getCount();
            int limit = Math.min(stack.getMaxStackSize(), candidate.getMaxStackSize(stack));
            if (compatible && limit - currentCount >= stack.getCount()) return candidate;
        }
        return null;
    }

    static ItemStack putInSlot(StorageManagerGUIMenu menu, Slot destination, ItemStack stack) {
ItemStack present = destination.getItem();
        if (present.isEmpty()) {
            destination.set(stack.copy());
            return ItemStack.EMPTY;
        }
        if (!ItemStack.isSameItemSameComponents(present, stack)) return stack;
        int limit = Math.min(stack.getMaxStackSize(), destination.getMaxStackSize(stack));
        int moved = Math.min(stack.getCount(), limit - present.getCount());
        if (moved <= 0) return stack;
        present.grow(moved);
        destination.setChanged();
        return stack.copyWithCount(stack.getCount() - moved);
    }

    static ConnectedDestination findConnectedSlot(StorageManagerGUIMenu menu, ServerPlayer player, ItemStack stack) {
        UUID terminalId = menu.terminalId;
UUID id = menu.terminalId();
        if (id == null) return null;
        List<TerminalConnection> connections = TerminalSavedData.get(player.level()).connections(id);
        if (connections.isEmpty() || !menu.canUseConnectedInventories(player, true)) return null;
        for (TerminalConnection connection : connections) {
            if (!MenuInsertionLogic.filterAllowsInsertion(menu, connection, stack)) continue;
            InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, connection, true);
            if (resolution.status() != ConnectionStatus.AVAILABLE || resolution.adapter() == null) continue;
            IItemHandler handler = resolution.adapter().handler();
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                if (!handler.getStackInSlot(slot).isEmpty() || !handler.isItemValid(slot, stack)) continue;
                if (MenuInsertionLogic.simulateIntoDestinations(menu, stack, stack.getCount(),
                        List.of(new RemoteDestination(handler, slot, connection))) == stack.getCount()) {
                    return new ConnectedDestination(handler, slot, connection);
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
                if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, stack)) return stack;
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


    private static CraftingOutputInsertion insertCraftingOutput(StorageManagerGUIMenu menu, Player player, ItemStack output, ConnectedDestination previousRemote) {
        Slot destination = findPlayerSlot(menu, menu.mainInventoryStart, menu.hotbarStart, output);
        if (destination == null) destination = findPlayerSlot(menu, menu.hotbarStart, menu.hotbarStart + 9, output);
        if (destination != null) { putInSlot(menu, destination, output); return new CraftingOutputInsertion(true, previousRemote); }
        if (!(player instanceof ServerPlayer serverPlayer) || !menu.canUseConnectedInventories(serverPlayer, true)) return new CraftingOutputInsertion(false, previousRemote);
        ConnectedDestination connected = previousRemote != null && canInsertConnectedStack(menu, previousRemote, output) ? previousRemote : findConnectedSlot(menu, serverPlayer, output);
        if (connected == null) return new CraftingOutputInsertion(false, previousRemote);
        ItemStack moving = output.copy();
        if (!MenuInsertionLogic.filterAllowsInsertion(menu, connected.connection(), moving)) return new CraftingOutputInsertion(false, previousRemote);
        int inserted = MenuInsertionLogic.insertRemoteSlot(menu, connected.handler(), connected.slot(), moving, moving.getCount(), connected.connection());
        return new CraftingOutputInsertion(inserted == output.getCount(), connected);
    }
}