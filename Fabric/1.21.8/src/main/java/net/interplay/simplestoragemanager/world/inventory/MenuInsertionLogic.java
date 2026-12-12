package net.interplay.simplestoragemanager.world.inventory;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundSource;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.interplay.simplestoragemanager.access.InventoryAccess;
import net.interplay.simplestoragemanager.access.AccessRule;
import net.interplay.simplestoragemanager.config.SimplestoragemanagerConfig;
import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.access.InventoryAdapter;
import net.interplay.simplestoragemanager.access.MultiblockDiscovery;
import net.interplay.simplestoragemanager.data.TerminalConnection;
import net.interplay.simplestoragemanager.data.TerminalDataComponents;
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
import net.interplay.simplestoragemanager.integration.StorageDrawersManualClicks;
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

/** Responsibilities extracted from {@link StorageManagerGUIMenu} (Fabric 1.21.8). */
final class MenuInsertionLogic {
    private MenuInsertionLogic() { }

    static int insertIntoRememberedOrigins(StorageManagerGUIMenu menu, ItemStack stack, int maximum) {
        if (!(menu.entity instanceof ServerPlayer player) || stack.isEmpty() || maximum <= 0
        || !menu.inventoryLockEnabled(player)) return 0;
        UUID id = menu.terminalId();
        if (id == null) return 0;
        List<TerminalConnection> currentConnections = TerminalSavedData.get(player.level()).connections(id);
        int inserted = 0;
        List<TerminalConnection> visited = new ArrayList<>();
        for (TerminalOriginMemory.OriginRecord record : TerminalOriginMemory.records(player, id)) {
        if (stack.isEmpty() || inserted >= maximum) break;
        if (!ItemStack.isSameItemSameComponents(record.item(), stack)) continue;
        if (visited.stream().anyMatch(connection -> menu.sameOriginConnection(connection, record.connection()))) {
        continue;
        }
        visited.add(record.connection());
        List<TerminalOriginMemory.OriginRecord> originRecords = TerminalOriginMemory.records(player, id).stream()
        .filter(candidate -> ItemStack.isSameItemSameComponents(candidate.item(), stack)
        && menu.sameOriginConnection(candidate.connection(), record.connection()))
        .toList();
        TerminalConnection current = currentConnections.stream()
        .filter(connection -> menu.sameOriginConnection(connection, record.connection()))
        .findFirst().orElse(null);
        if (current == null) {
        MenuTransferLogic.discardOriginRecords(menu, player, id, originRecords);
        continue;
        }
        InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, current, true);
        if (resolution.status() != ConnectionStatus.AVAILABLE || resolution.adapter() == null) {
        MenuTransferLogic.discardOriginRecords(menu, player, id, originRecords);
        continue;
        }
        int pending = originRecords.stream().mapToInt(TerminalOriginMemory.OriginRecord::remaining).sum();
        int requested = Math.min(Math.min(stack.getCount(), maximum - inserted), pending);
        if (requested <= 0) continue;
        int moved = MenuInsertionLogic.insertIntoOriginInventory(menu, resolution.adapter().handler(), stack, requested, current);
        if (moved > 0) {
        stack.shrink(moved);
        inserted += moved;
        MenuTransferLogic.consumeOriginRecords(menu, player, id, originRecords, moved);
        }
        }
        return inserted;

    }

    static int insertIntoOriginInventory(StorageManagerGUIMenu menu, InventoryAccess handler, ItemStack stack, int requested,
                                          TerminalConnection connection) {
        if (stack.isEmpty() || requested <= 0) return 0;
        // Devolver itens ao inventário de origem ainda está sujeito ao filtro de destino daquela conexão.
        return MenuInsertionLogic.insertIntoDestinations(menu, stack, requested, MenuInsertionLogic.destinationsFor(menu, handler, 0, handler.getSlots(), connection));

    }

    static List<RemoteDestination> displayedDestinations(StorageManagerGUIMenu menu) {
        List<RemoteDestination> destinations = new ArrayList<>();
        for (ServerSection section : menu.serverSections) {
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
        return destinations;

    }

    static void returnToRemoteSlot(StorageManagerGUIMenu menu, InventoryAccess handler, int slot, ItemStack stack,
                                    TerminalConnection connection) {
        if (stack.isEmpty()) return;
        // Devolver itens ao inventário de origem ainda está sujeito ao filtro de destino daquela conexão.
        MenuInsertionLogic.insertRemoteSlot(menu, handler, slot, stack, stack.getCount(), connection);
        if (!stack.isEmpty() && menu.entity instanceof ServerPlayer player) {
        player.getInventory().placeItemBackInInventory(stack);
        }

    }

    static ItemStack extractRemoteSlot(StorageManagerGUIMenu menu, InventoryAccess handler, int slot, int requested,
                                        TerminalConnection connection) {
        if (requested <= 0 || slot < 0 || slot >= handler.getSlots()) return ItemStack.EMPTY;
        ItemStack existing = handler.getStackInSlot(slot).copy();
        if (existing.isEmpty()) return ItemStack.EMPTY;
        ItemStack simulated = handler.extractItem(slot, requested, true);
        if (simulated.isEmpty() || !ItemStack.isSameItemSameComponents(existing, simulated)) return ItemStack.EMPTY;
        int amount = Math.min(requested, simulated.getCount());
        if (amount <= 0) return ItemStack.EMPTY;
        ItemStack extracted = handler.extractItem(slot, amount, false);
        if (extracted.isEmpty() || !ItemStack.isSameItemSameComponents(existing, extracted)) {
        MenuInsertionLogic.returnToRemoteSlot(menu, handler, slot, extracted, connection);
        return ItemStack.EMPTY;
        }
        if (extracted.getCount() > amount) {
        int excessCount = extracted.getCount() - amount;
        ItemStack excess = extracted.copyWithCount(excessCount);
        extracted.shrink(excessCount);
        MenuInsertionLogic.returnToRemoteSlot(menu, handler, slot, excess, connection);
        }
        return extracted;

    }

    static boolean canAcceptRemoteSlot(StorageManagerGUIMenu menu, InventoryAccess handler, int slot, ItemStack stack) {
        ItemStack existing = handler.getStackInSlot(slot);
        if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, stack)) return false;
        if (!handler.isItemValid(slot, stack)) return false;
        ItemStack simulatedRemainder = handler.insertItem(slot, stack.copyWithCount(1), true);
        return MenuInsertionLogic.isValidRemainder(menu, stack, 1, simulatedRemainder)
        && simulatedRemainder.getCount() == 0;

    }

    static int insertRemoteSlot(StorageManagerGUIMenu menu, InventoryAccess handler, int slot, ItemStack carried, int requested,
                                 TerminalConnection connection) {
        if (carried.isEmpty() || requested <= 0) return 0;
        if (!MenuInsertionLogic.filterAllowsInsertion(menu, connection, carried)) return 0;
        ItemStack existing = handler.getStackInSlot(slot);
        if ((!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, carried))
        || !handler.isItemValid(slot, carried)) return 0;
        int offeredCount = Math.min(requested, carried.getCount());
        if (offeredCount <= 0) return 0;

        ItemStack offered = carried.copyWithCount(offeredCount);
        ItemStack simulatedRemainder = handler.insertItem(slot, offered, true);
        if (!MenuInsertionLogic.isValidRemainder(menu, carried, offeredCount, simulatedRemainder)) return 0;
        int accepted = offeredCount - simulatedRemainder.getCount();
        if (accepted <= 0) return 0;

        ItemStack remainder = handler.insertItem(slot, carried.copyWithCount(accepted), false);
        if (!MenuInsertionLogic.isValidRemainder(menu, carried, accepted, remainder)) return 0;
        int inserted = accepted - remainder.getCount();
        carried.shrink(inserted);
        return inserted;

    }

    static boolean filterAllowsInsertion(StorageManagerGUIMenu menu, TerminalConnection connection, ItemStack stack) {
        if (stack.isEmpty() || connection == null) return true;
        InventoryFilterLogic.FilterConfig config = TerminalSavedData.get((ServerLevel) menu.world)
        .getFilterConfig(connection.connectionId());
        return InventoryFilterLogic.isInsertAllowed(config, stack);

    }

    static boolean moveRemoteToPlayer(StorageManagerGUIMenu menu, ServerPlayer player, InventoryAdapter adapter, int slot) {
        InventoryAccess sourceHandler = adapter.handler();
        ItemStack source = sourceHandler.getStackInSlot(slot).copy();
        if (source.isEmpty()) return false;
        int requested = TerminalInsertionRules.shiftExtractionCount(
        source.getCount(), source.getMaxStackSize());
        ItemStack simulatedExtraction = sourceHandler.extractItem(slot, requested, true);
        if (!ItemStack.isSameItemSameComponents(source, simulatedExtraction) || simulatedExtraction.isEmpty()) {
        return false;
        }

        int playerCapacity = MenuInsertionLogic.simulatePlayerInsertion(menu, simulatedExtraction, Math.min(requested, simulatedExtraction.getCount()));
        int amount = TerminalInsertionRules.confirmedTransferCount(
        requested, simulatedExtraction.getCount(), playerCapacity);
        if (amount <= 0) return false;

        ItemStack extracted = MenuInsertionLogic.extractRemoteSlot(menu, sourceHandler, slot, amount, adapter.connection());
        if (!ItemStack.isSameItemSameComponents(source, extracted) || extracted.isEmpty()) {
        return false;
        }
        int extractedCount = extracted.getCount();
        ItemStack offered = extracted.copy();
        MenuCraftingLogic.insertIntoPlayerInventory(menu, offered);
        int inserted = extractedCount - offered.getCount();
        if (inserted > 0) {
        menu.recordExtraction(player, adapter.connection(), slot, extracted.copyWithCount(inserted));
        }
        if (!offered.isEmpty()) MenuInsertionLogic.returnToRemoteSlot(menu, sourceHandler, slot, offered, adapter.connection());
        return inserted > 0;

    }

    static int simulatePlayerInsertion(StorageManagerGUIMenu menu, ItemStack stack, int requested) {
        int inserted = MenuInsertionLogic.simulateIntoPlayerRange(menu, stack, requested, menu.mainInventoryStart, menu.hotbarStart);
        return inserted + MenuInsertionLogic.simulateIntoPlayerRange(menu, stack, requested - inserted, menu.hotbarStart, menu.hotbarStart + 9);

    }

    static int simulateIntoPlayerRange(StorageManagerGUIMenu menu, ItemStack stack, int requested, int start, int end) {
        if (stack.isEmpty() || requested <= 0) return 0;
        // Player inventory ranges are not remote connections, so no filter applies.
        List<RemoteDestination> destinations = MenuInsertionLogic.destinationsFor(menu, MenuCraftingLogic.playerRangeHandler(menu, start, end, stack), 0, end - start, null);
        return MenuInsertionLogic.simulateIntoDestinations(menu, stack, requested, destinations);

    }

    static List<RemoteDestination> destinationsFor(StorageManagerGUIMenu menu, InventoryAccess handler, int start, int end,
                                                    TerminalConnection connection) {
        List<RemoteDestination> destinations = new ArrayList<>();
        for (int slot = Math.max(0, start); slot < Math.min(handler.getSlots(), end); slot++) {
        destinations.add(new RemoteDestination(handler, slot, connection));
        }
        return destinations;

    }

    static int insertIntoDestinations(StorageManagerGUIMenu menu, ItemStack stack, int requested, List<RemoteDestination> destinations) {
        return MenuInsertionLogic.insertIntoDestinations(menu, stack, requested, destinations, false);

    }

    static int insertIntoDestinations(StorageManagerGUIMenu menu, ItemStack stack, int requested, List<RemoteDestination> destinations,
                                       boolean emptySlotsOnly) {
        if (stack.isEmpty() || requested <= 0) return 0;
        int inserted = 0;
        int firstPass = emptySlotsOnly ? 1 : 0;
        for (int pass = firstPass; pass < TerminalInsertionRules.PASS_COUNT && inserted < requested; pass++) {
        for (RemoteDestination destination : destinations) {
        if (inserted >= requested || stack.isEmpty()) break;
        InventoryAccess handler = destination.handler();
        int slot = destination.slot();
        ItemStack existing = handler.getStackInSlot(slot);
        if (!MenuInsertionLogic.acceptsInsertionSlot(menu, existing, stack, pass) || !handler.isItemValid(slot, stack)) continue;
        // Um filtro que nega o item remove o destino da busca: a procura segue para o próximo
        // inventário conectado com slot válido, mantendo a pilha no player apenas quando nenhum
        // slot aceito existir.
        if (!MenuInsertionLogic.filterAllowsInsertion(menu, destination.connection(), stack)) continue;
        inserted += MenuInsertionLogic.insertRemoteSlot(menu, handler, slot, stack, requested - inserted, destination.connection());
        }
        }
        return inserted;

    }

    static int simulateIntoDestinations(StorageManagerGUIMenu menu, ItemStack stack, int requested,
                                         List<RemoteDestination> destinations) {
        if (stack.isEmpty() || requested <= 0) return 0;
        int remaining = Math.min(requested, stack.getCount());
        for (int pass = 0; pass < TerminalInsertionRules.PASS_COUNT && remaining > 0; pass++) {
        for (RemoteDestination destination : destinations) {
        if (remaining <= 0) break;
        InventoryAccess handler = destination.handler();
        int slot = destination.slot();
        ItemStack existing = handler.getStackInSlot(slot);
        if (!MenuInsertionLogic.acceptsInsertionSlot(menu, existing, stack, pass) || !handler.isItemValid(slot, stack)) continue;
        ItemStack offered = stack.copyWithCount(remaining);
        ItemStack remainder = handler.insertItem(slot, offered, true);
        if (!MenuInsertionLogic.isValidRemainder(menu, stack, remaining, remainder)) continue;
        remaining -= offered.getCount() - remainder.getCount();
        }
        }
        return Math.min(requested, stack.getCount()) - remaining;

    }

    static boolean isValidRemainder(StorageManagerGUIMenu menu, ItemStack original, int offeredCount, ItemStack remainder) {
        return remainder.isEmpty()
        || ItemStack.isSameItemSameComponents(original, remainder)
        && remainder.getCount() >= 0 && remainder.getCount() <= offeredCount;

    }

    static boolean acceptsInsertionSlot(StorageManagerGUIMenu menu, ItemStack existing, ItemStack incoming, int pass) {
        boolean empty = existing.isEmpty();
        boolean matches = !empty && ItemStack.isSameItemSameComponents(existing, incoming);
        return TerminalInsertionRules.acceptsSlot(empty, matches, pass);

    }

}
