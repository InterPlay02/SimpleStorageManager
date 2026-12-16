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
final class MenuShiftDragLogic {
    private MenuShiftDragLogic() { }

    static void handleShiftDragPreview(StorageManagerGUIMenu menu, ServerPlayer player, TerminalShiftDragPreviewRequestPayload request) {
        long latestShiftDragPreviewRequestId = menu.latestShiftDragPreviewRequestId;
        ShiftDragSnapshot latestShiftDragPreviewSnapshot = menu.latestShiftDragPreviewSnapshot;
        final Level world = menu.world;
if (world.isClientSide() || !menu.stillValid(player) || request.requestId() < 0
                || request.requestId() < latestShiftDragPreviewRequestId
                || request.menuSlots().isEmpty() || request.menuSlots().size() > 256) return;
        ShiftDragPlanResult result = buildShiftDragPlan(menu, player, request.menuSlots());
        menu.latestShiftDragPreviewRequestId = request.requestId();
        menu.latestShiftDragPreviewSnapshot = result.complete() ? result.snapshot() : null;
        if (!result.complete()) {
            player.connection.send(new TerminalShiftDragPreviewPayload(
                    request.requestId(), false, List.of(), List.of(), List.of()));
            return;
        }
        List<TerminalShiftDragPreviewPayload.SourceResult> sources = new ArrayList<>();
        for (ShiftDragPlanner.SourceResult source : result.plan().sources()) {
            ItemStack initial = result.sourceStacks().get(source.menuSlot());
            ItemStack remaining = source.remaining() <= 0
                    ? ItemStack.EMPTY : initial.copyWithCount(source.remaining());
            sources.add(new TerminalShiftDragPreviewPayload.SourceResult(source.menuSlot(), remaining));
        }
        List<TerminalShiftDragPreviewPayload.RemoteResult> destinations = new ArrayList<>();
        List<TerminalShiftDragPreviewPayload.PlayerResult> playerDestinations = new ArrayList<>();
        for (ShiftDragPlanner.DestinationResult destination : result.plan().destinations()) {
            if (destination.section() == PLAYER_DESTINATION_SECTION) {
                Slot target = result.playerDestinations().get(destination.slot());
                if (target == null) continue;
                ItemStack initial = target.getItem();
                ItemStack planned = destination.count() <= 0 ? ItemStack.EMPTY
                        : destination.itemType() >= 0
                        ? result.itemTypes().get(destination.itemType()).copyWithCount(destination.count())
                        : initial.copyWithCount(destination.count());
                if (!ItemStack.matches(initial, planned)) {
                    playerDestinations.add(new TerminalShiftDragPreviewPayload.PlayerResult(
                            destination.slot(), planned));
                }
                continue;
            }
            PreviewTarget target = result.targets().get(destinationKey(menu, destination.section(), destination.slot()));
            if (target == null) continue;
            ItemStack initial = target.adapter().handler().getStackInSlot(target.handlerSlot());
            ItemStack planned = destination.count() <= 0 ? ItemStack.EMPTY
                    : destination.itemType() >= 0
                    ? result.itemTypes().get(destination.itemType()).copyWithCount(destination.count())
                    : initial.copyWithCount(destination.count());
            if (!ItemStack.matches(initial, planned)) {
                destinations.add(new TerminalShiftDragPreviewPayload.RemoteResult(
                        destination.section(), destination.slot(),
                        target.adapter().connection().connectionId(), target.handlerSlot(), planned));
            }
        }
        player.connection.send(new TerminalShiftDragPreviewPayload(
                request.requestId(), true, sources, destinations, playerDestinations));
    }

    static void handleMenuShiftDrag(StorageManagerGUIMenu menu, ServerPlayer player, List<Integer> dragSlots, long previewRequestId) {
        final int craftingResultIndex = menu.craftingResultIndex;
        long latestShiftDragPreviewRequestId = menu.latestShiftDragPreviewRequestId;
        ShiftDragSnapshot latestShiftDragPreviewSnapshot = menu.latestShiftDragPreviewSnapshot;
        UUID terminalId = menu.terminalId;
boolean playerInventoryDrag = !dragSlots.isEmpty()
                && dragSlots.stream().allMatch(menu::isPlayerInventorySlot);
        boolean specialSlotExtraction = !dragSlots.isEmpty()
                && menu.isShiftDragExtractionPreviewSlot(dragSlots.get(0));
        if (playerInventoryDrag || specialSlotExtraction) {
            if (playerInventoryDrag && !menu.canUseConnectedInventories(player, true)) return;
            ShiftDragPlanResult plan = buildShiftDragPlan(menu, player, dragSlots);
            if (plan.complete()) {
                if (previewRequestId > 0 && (previewRequestId != latestShiftDragPreviewRequestId
                        || latestShiftDragPreviewSnapshot == null
                        || !latestShiftDragPreviewSnapshot.matches(plan.snapshot()))) return;
                executeShiftDragPlan(menu, player, plan);
                return;
            }
            if (previewRequestId > 0) {
                player.displayClientMessage(Component.translatable(
                        "message.simplestoragemanager.shift_drag_preview_unavailable"), true);
                return;
            }
        }
        boolean canDepositPlayerItems = menu.canUseConnectedInventories(player, true);
        UUID id = menu.terminalId();
        List<TerminalConnection> connections = id == null ? List.of()
                : TerminalSavedData.get(player.level()).connections(id);
        canDepositPlayerItems &= !connections.isEmpty();
        List<RemoteDestination> destinations = canDepositPlayerItems ? MenuInsertionLogic.displayedDestinations(menu) : List.of();
        Set<Integer> seen = new HashSet<>();
        for (int index : dragSlots) {
            if (seen.size() >= 256 || !seen.add(index) || index < 0 || index >= menu.slots.size()
                    || menu.isTerminalSlot(index)) continue;
            Slot source = menu.slots.get(index);
            if (!source.hasItem() || !source.mayPickup(player)) continue;
            if (index == craftingResultIndex) {
                MenuCraftingLogic.quickMoveCraftingResult(menu, player);
                continue;
            }
            if (menu.isOutsidePlayerInventorySlot(index)) {
                MenuCraftingLogic.quickMoveOutsideSlot(menu, player, index);
                continue;
            }
            if (!menu.isPlayerInventorySlot(index) || !canDepositPlayerItems) continue;

            ItemStack moving = source.getItem().copy();
            ItemStack original = moving.copy();
            ItemStack itemType = moving.copyWithCount(1);
            List<TerminalOriginMemory.OriginRecord> origins = MenuTransferLogic.matchingOriginRecords(menu, player, id, moving);
            boolean lockedWithoutOrigin = menu.inventoryLockEnabled(player) && origins.isEmpty();
            if (!lockedWithoutOrigin) MenuInsertionLogic.insertIntoRememberedOrigins(menu, moving, moving.getCount());
            int inserted = MenuInsertionLogic.insertIntoDestinations(menu, moving, moving.getCount(), destinations, lockedWithoutOrigin);
            MenuTransferLogic.consumeMatchingOriginRecords(menu, player, id, itemType, inserted);
            int transferred = original.getCount() - moving.getCount();
            if (transferred <= 0) continue;
            source.set(moving);
            source.onTake(player, original.copyWithCount(transferred));
        }
        player.getInventory().setChanged();
    }

    static ShiftDragPlanResult buildShiftDragPlan(StorageManagerGUIMenu menu, ServerPlayer player, List<Integer> dragSlots) {
if (dragSlots.isEmpty()) return ShiftDragPlanResult.incomplete();
        int firstSlot = dragSlots.get(0);
        if (menu.isPlayerInventorySlot(firstSlot)) {
            return buildPlayerInventoryShiftDragPlan(menu, player, dragSlots);
        }
        if (menu.isOutsidePlayerInventorySlot(firstSlot)) {
            return buildSpecialSlotExtractionPlan(menu, player, dragSlots);
        }
        return ShiftDragPlanResult.incomplete();
    }

    static ShiftDragPlanResult buildPlayerInventoryShiftDragPlan(StorageManagerGUIMenu menu, ServerPlayer player, List<Integer> dragSlots) {
        String search = menu.search;
        UUID terminalId = menu.terminalId;
List<Integer> orderedSources = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        Map<Integer, ItemStack> sourceStacks = new HashMap<>();
        List<ItemStack> itemTypes = new ArrayList<>();
        for (int index : dragSlots) {
            if (orderedSources.size() >= 256 || !seen.add(index)) continue;
            if (!menu.isPlayerInventorySlot(index)) return ShiftDragPlanResult.incomplete();
            ItemStack stack = menu.slots.get(index).getItem().copy();
            orderedSources.add(index);
            sourceStacks.put(index, stack);
            if (!stack.isEmpty()) findOrAddItemType(menu, itemTypes, stack);
        }
        if (orderedSources.isEmpty()) return ShiftDragPlanResult.incomplete();

        UUID id = menu.terminalId();
        boolean locked = menu.inventoryLockEnabled(player);
        List<TerminalOriginMemory.OriginRecord> originRecords = id == null
                ? List.of() : TerminalOriginMemory.records(player, id);
        if (locked && !search.isBlank() && orderedSources.stream()
                .map(sourceStacks::get).filter(stack -> !stack.isEmpty())
                .anyMatch(stack -> originRecords.stream().anyMatch(record ->
                        ItemStack.isSameItemSameComponents(record.item(), stack)))) {
            return ShiftDragPlanResult.incomplete();
        }

        List<PreviewTarget> previewTargets = menu.canUseConnectedInventories(player, false)
                ? shiftDragPreviewTargets(menu) : List.of();
        Map<Long, PreviewTarget> targetsByKey = new HashMap<>();
        for (PreviewTarget target : previewTargets) {
            targetsByKey.put(destinationKey(menu, target.section(), target.slot()), target);
        }

        Map<Integer, List<TerminalOriginMemory.OriginRecord>> recordsByType = new HashMap<>();
        for (int sourceSlot : orderedSources) {
            ItemStack source = sourceStacks.get(sourceSlot);
            if (source.isEmpty()) continue;
            int type = findItemType(menu, itemTypes, source);
            recordsByType.computeIfAbsent(type, ignored -> originRecords.stream()
                    .filter(record -> ItemStack.isSameItemSameComponents(record.item(), source))
                    .toList());
        }

        List<ShiftDragPlanner.Source> plannerSources = new ArrayList<>();
        List<SourceSnapshot> sourceSnapshots = new ArrayList<>();
        for (int sourceSlot : orderedSources) {
            ItemStack source = sourceStacks.get(sourceSlot);
            sourceSnapshots.add(new SourceSnapshot(sourceSlot, source.copy()));
            int type = source.isEmpty() ? -1 : findItemType(menu, itemTypes, source);
            List<TerminalOriginMemory.OriginRecord> matchingOrigins =
                    recordsByType.getOrDefault(type, List.of());
            int originBudget = matchingOrigins.stream()
                    .mapToInt(TerminalOriginMemory.OriginRecord::remaining).sum();
            plannerSources.add(new ShiftDragPlanner.Source(sourceSlot, type,
                    source.isEmpty() ? 0 : source.getCount(),
                    false, locked ? originBudget : 0));
        }

        List<ShiftDragPlanner.Destination> plannerDestinations = new ArrayList<>();
        List<DestinationSnapshot> destinationSnapshots = new ArrayList<>();
        for (PreviewTarget target : previewTargets) {
            IItemHandler handler = target.adapter().handler();
            ItemStack existing = handler.getStackInSlot(target.handlerSlot()).copy();
            destinationSnapshots.add(new DestinationSnapshot(target.section(), target.slot(),
                    target.adapter().connection().connectionId(), target.handlerSlot(), existing,
                    handler.getSlotLimit(target.handlerSlot()), target.adapter().implementationKind()));
            int existingType = existing.isEmpty() ? -1 : findItemType(menu, itemTypes, existing);
            if (existingType < 0 && !existing.isEmpty()) existingType = -2;
            Set<Integer> originTypes = new HashSet<>();
            Map<Integer, Integer> originOrder = new HashMap<>();
            for (Map.Entry<Integer, List<TerminalOriginMemory.OriginRecord>> entry : recordsByType.entrySet()) {
                List<TerminalConnection> originConnections = new ArrayList<>();
                for (TerminalOriginMemory.OriginRecord record : entry.getValue()) {
                    if (originConnections.stream().noneMatch(connection ->
                            menu.sameOriginConnection(connection, record.connection()))) {
                        originConnections.add(record.connection());
                    }
                }
                for (int originIndex = 0; originIndex < originConnections.size(); originIndex++) {
                    if (menu.sameOriginConnection(target.adapter().connection(), originConnections.get(originIndex))) {
                        originTypes.add(entry.getKey());
                        originOrder.put(entry.getKey(), originIndex);
                        break;
                    }
                }
            }
            Map<Integer, Integer> maxCounts = new HashMap<>();
            for (int type = 0; type < itemTypes.size(); type++) {
                ItemStack incoming = itemTypes.get(type);
                if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, incoming)) continue;
                // O filtro do inventÃ¡rio destino nega o item recebido: a oferta fica sem capacidade, o
                // planejador segue para o prÃ³ximo inventÃ¡rio conectado e sÃ³ devolve a pilha ao player
                // quando nenhum slot vÃ¡lido e aceito existir.
                maxCounts.put(type, ShiftDragInsertionRules.effectiveCapacity(
                        simulatedShiftDragTotalLimit(menu, target, existing, incoming),
                        MenuInsertionLogic.filterAllowsInsertion(menu, target.adapter().connection(), incoming)));
            }
            plannerDestinations.add(new ShiftDragPlanner.Destination(target.section(), target.slot(),
                    existingType, existing.isEmpty() ? 0 : existing.getCount(),
                    originTypes, originOrder, maxCounts));
        }
        ShiftDragPlanner.Plan plan = ShiftDragPlanner.plan(plannerSources, plannerDestinations);
        ShiftDragSnapshot snapshot = new ShiftDragSnapshot(
                sourceSnapshots, destinationSnapshots, List.of(), plan);
        return new ShiftDragPlanResult(true, plan, targetsByKey, Map.of(), sourceStacks, itemTypes,
                snapshot, false);
    }

    static ShiftDragPlanResult buildSpecialSlotExtractionPlan(StorageManagerGUIMenu menu, ServerPlayer player, List<Integer> dragSlots) {
        final int hotbarStart = menu.hotbarStart;
        final int mainInventoryStart = menu.mainInventoryStart;
        final int upgradeStart = menu.upgradeStart;
List<Integer> orderedSources = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        Map<Integer, ItemStack> sourceStacks = new HashMap<>();
        List<ItemStack> itemTypes = new ArrayList<>();
        for (int index : dragSlots) {
            if (orderedSources.size() >= 256 || !seen.add(index)
                    || index < 0 || index >= menu.slots.size()) continue;
            if (!menu.isShiftDragExtractionPreviewSlot(index)
                    || menu.isTerminalSlot(index)) continue;
            ItemStack stack = menu.slots.get(index).getItem().copy();
            orderedSources.add(index);
            sourceStacks.put(index, stack);
            if (!stack.isEmpty()) findOrAddItemType(menu, itemTypes, stack);
        }
        if (orderedSources.isEmpty()) return ShiftDragPlanResult.incomplete();

        Map<Integer, Slot> playerDestinations = new HashMap<>();
        List<PlayerDestinationSnapshot> destinationSnapshots = new ArrayList<>();
        List<ShiftDragPlanner.Destination> plannerDestinations = new ArrayList<>();
        for (int index = mainInventoryStart; index < hotbarStart + 9; index++) {
            Slot target = menu.slots.get(index);
            if (menu.isTerminalSlot(index)) continue;
            playerDestinations.put(index, target);
            ItemStack existing = target.getItem().copy();
            Map<Integer, Integer> maxCounts = new HashMap<>();
            for (int type = 0; type < itemTypes.size(); type++) {
                ItemStack incoming = itemTypes.get(type);
                if (!target.mayPlace(incoming)
                        || !existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, incoming)) {
                    continue;
                }
                maxCounts.put(type, Math.min(incoming.getMaxStackSize(), target.getMaxStackSize(incoming)));
            }
            destinationSnapshots.add(new PlayerDestinationSnapshot(
                    index, existing, target.getMaxStackSize(), maxCounts));
            int existingType = existing.isEmpty() ? -1 : findItemType(menu, itemTypes, existing);
            if (existingType < 0 && !existing.isEmpty()) existingType = -2;
            plannerDestinations.add(new ShiftDragPlanner.Destination(
                    PLAYER_DESTINATION_SECTION, index, existingType,
                    existing.isEmpty() ? 0 : existing.getCount(),
                    Set.of(), Map.of(), maxCounts));
        }

        List<ShiftDragPlanner.Source> plannerSources = new ArrayList<>();
        List<SourceSnapshot> sourceSnapshots = new ArrayList<>();
        ShiftDragPlanner.Plan plan = null;
        boolean hasLevel2 = !menu.slots.get(upgradeStart + UpgradeSlotRules.MIDDLE_SLOT).getItem().isEmpty();
        boolean hasLevel3 = !menu.slots.get(upgradeStart + UpgradeSlotRules.TOP_SLOT).getItem().isEmpty();
        for (int sourceSlot : orderedSources) {
            Slot source = menu.slots.get(sourceSlot);
            int upgradeSlot = sourceSlot - upgradeStart;
            boolean upgradeSource = upgradeSlot >= UpgradeSlotRules.TOP_SLOT
                    && upgradeSlot <= UpgradeSlotRules.BOTTOM_SLOT;
            if (upgradeSource) {
                if (!UpgradeSlotRules.canRemove(upgradeSlot, hasLevel2, hasLevel3)) continue;
            } else if (!source.mayPickup(player)) {
                continue;
            }

            ItemStack stack = sourceStacks.get(sourceSlot);
            if (stack.isEmpty()) continue;
            sourceSnapshots.add(new SourceSnapshot(sourceSlot, stack));
            int type = findItemType(menu, itemTypes, stack);
            plannerSources.add(new ShiftDragPlanner.Source(
                    sourceSlot, type, stack.getCount(), false, 0));
            plan = ShiftDragPlanner.plan(plannerSources, plannerDestinations);

            if (upgradeSource
                    && plan.sources().get(plan.sources().size() - 1).remaining() == 0) {
                if (upgradeSlot == UpgradeSlotRules.TOP_SLOT) hasLevel3 = false;
                if (upgradeSlot == UpgradeSlotRules.MIDDLE_SLOT) hasLevel2 = false;
            }
        }
        if (plan == null) return ShiftDragPlanResult.incomplete();
        ShiftDragSnapshot snapshot = new ShiftDragSnapshot(
                sourceSnapshots, List.of(), destinationSnapshots, plan);
        return new ShiftDragPlanResult(true, plan, Map.of(), playerDestinations,
                sourceStacks, itemTypes, snapshot, true);
    }

    static List<PreviewTarget> shiftDragPreviewTargets(StorageManagerGUIMenu menu) {
        List<ServerSection> serverSections = menu.serverSections;
List<PreviewTarget> targets = new ArrayList<>();
        Map<UUID, InventoryAdapter> resolved = new HashMap<>();
        for (int sectionIndex = 0; sectionIndex < serverSections.size(); sectionIndex++) {
            ServerSection section = serverSections.get(sectionIndex);
            if (!section.searchResults().isEmpty()) {
                for (int visibleSlot = 0; visibleSlot < section.searchResults().size(); visibleSlot++) {
                    SearchEntry entry = section.searchResults().get(visibleSlot);
                    InventoryAdapter adapter = resolvePreviewAdapter(menu, entry.connection(), resolved);
                    if (adapter != null && entry.slot() < adapter.getSlots()) {
                        targets.add(new PreviewTarget(sectionIndex, visibleSlot, entry.slot(), adapter));
                    }
                }
                continue;
            }
            if (section.connection() == null) continue;
            InventoryAdapter adapter = resolvePreviewAdapter(menu, section.connection(), resolved);
            if (adapter == null) continue;
            for (int slot = 0; slot < Math.min(section.slotCount(), adapter.getSlots()); slot++) {
                targets.add(new PreviewTarget(sectionIndex, slot, slot, adapter));
            }
        }
        return targets;
    }

    static int simulatedShiftDragTotalLimit(StorageManagerGUIMenu menu, PreviewTarget target, ItemStack existing, ItemStack incoming) {
        final Level world = menu.world;
IItemHandler handler = target.adapter().handler();
        int slot = target.handlerSlot();
        int existingCount = existing.isEmpty() ? 0 : existing.getCount();
        int slotLimit = Math.max(0, handler.getSlotLimit(slot));
        int ceiling = (target.adapter().implementationKind()
                == TerminalConnection.ImplementationKind.VANILLA_CONTAINER
                || target.adapter().implementationKind() == TerminalConnection.ImplementationKind.ENDER_CHEST)
                ? ShiftDragInsertionRules.vanillaTotalLimit(slotLimit, incoming.getMaxStackSize())
                : ShiftDragInsertionRules.moddedTotalLimit(slotLimit, incoming.getMaxStackSize());
        int offeredCount = Math.max(0, ceiling - existingCount);
        if (offeredCount == 0 || !handler.isItemValid(slot, incoming)) return existingCount;
        ItemStack offered = incoming.copyWithCount(offeredCount);
        int accepted;
        if (MenuTransferLogic.supportsSophisticatedManualClick(menu, target.adapter(), slot)) {
            accepted = SophisticatedStorageManualClicks.simulatedCapacity(world, target.adapter(), slot, offered);
        } else if (MenuTransferLogic.supportsStorageDrawersManualClick(menu, target.adapter(), slot)) {
            accepted = StorageDrawersManualClicks.simulatedCapacity(world, target.adapter(), slot, offered);
        } else {
            ItemStack remainder = handler.insertItem(slot, offered, true);
            if (!MenuInsertionLogic.isValidRemainder(menu, incoming, offeredCount, remainder)) return existingCount;
            accepted = offeredCount - remainder.getCount();
        }
        return existingCount + Math.max(0, Math.min(offeredCount, accepted));
    }

    static void executeShiftDragPlan(StorageManagerGUIMenu menu, ServerPlayer player, ShiftDragPlanResult result) {
        UUID terminalId = menu.terminalId;
if (result.playerDestinationPlan()) {
            executeSpecialSlotExtractionPlan(menu, player, result);
            return;
        }
        UUID id = menu.terminalId();
        if (id == null) return;
        for (ShiftDragPlanner.SourceResult sourceResult : result.plan().sources()) {
            int sourceSlot = sourceResult.menuSlot();
            if (sourceSlot < 0 || sourceSlot >= menu.slots.size()) continue;
            Slot source = menu.slots.get(sourceSlot);
            if (!source.hasItem() || !source.mayPickup(player)) continue;
            ItemStack moving = source.getItem().copy();
            ItemStack original = moving.copy();
            for (ShiftDragPlanner.Transfer transfer : result.plan().transfers()) {
                if (transfer.sourceMenuSlot() != sourceSlot || moving.isEmpty()) continue;
                PreviewTarget target = result.targets().get(destinationKey(menu, transfer.section(), transfer.slot()));
                if (target == null) continue;
                insertShiftDragSlot(menu, target, moving, transfer.count());
            }
            int transferred = original.getCount() - moving.getCount();
            if (transferred <= 0) continue;
            source.set(moving);
            source.onTake(player, original.copyWithCount(transferred));
            MenuTransferLogic.consumeMatchingOriginRecords(menu, player, id, original.copyWithCount(1), transferred);
        }
        player.getInventory().setChanged();
    }

    static void executeSpecialSlotExtractionPlan(StorageManagerGUIMenu menu, ServerPlayer player, ShiftDragPlanResult result) {
for (ShiftDragPlanner.SourceResult sourceResult : result.plan().sources()) {
            int sourceSlot = sourceResult.menuSlot();
            if (sourceSlot < 0 || sourceSlot >= menu.slots.size()) continue;
            Slot source = menu.slots.get(sourceSlot);
            if (!source.hasItem() || !source.mayPickup(player)) continue;
            ItemStack original = source.getItem().copy();
            int plannedCount = original.getCount() - sourceResult.remaining();
            if (plannedCount <= 0) continue;

            ItemStack extracted = source.remove(plannedCount);
            if (!ItemStack.isSameItemSameComponents(original, extracted)
                    || extracted.getCount() != plannedCount) {
                source.set(original);
                continue;
            }

            ItemStack moving = extracted.copy();
            for (ShiftDragPlanner.Transfer transfer : result.plan().transfers()) {
                if (transfer.sourceMenuSlot() != sourceSlot || moving.isEmpty()) continue;
                Slot destination = result.playerDestinations().get(transfer.slot());
                if (destination == null) continue;
                ItemStack offered = moving.copyWithCount(Math.min(transfer.count(), moving.getCount()));
                ItemStack remainder = MenuCraftingLogic.putInSlot(menu, destination, offered);
                moving.shrink(offered.getCount() - remainder.getCount());
            }
            int transferred = extracted.getCount() - moving.getCount();
            if (!moving.isEmpty()) {
                ItemStack sourceRemainder = source.getItem().copy();
                if (sourceRemainder.isEmpty()) {
                    source.set(moving);
                } else if (ItemStack.isSameItemSameComponents(sourceRemainder, moving)) {
                    sourceRemainder.grow(moving.getCount());
                    source.set(sourceRemainder);
                }
            }
            if (transferred > 0) source.onTake(player, extracted.copyWithCount(transferred));
        }
        player.getInventory().setChanged();
    }

    static int insertShiftDragSlot(StorageManagerGUIMenu menu, PreviewTarget target, ItemStack stack, int requested) {
        final Level world = menu.world;
if (stack.isEmpty() || requested <= 0) return 0;
        InventoryAdapter adapter = target.adapter();
        if (!MenuInsertionLogic.filterAllowsInsertion(menu, adapter.connection(), stack)) return 0;
        int slot = target.handlerSlot();
        if (adapter.implementationKind() == TerminalConnection.ImplementationKind.VANILLA_CONTAINER
                || adapter.implementationKind() == TerminalConnection.ImplementationKind.ENDER_CHEST) {
            int current = adapter.handler().getStackInSlot(slot).getCount();
            int limit = ShiftDragInsertionRules.vanillaTotalLimit(
                    adapter.handler().getSlotLimit(slot), stack.getMaxStackSize());
            return MenuInsertionLogic.insertRemoteSlot(menu, adapter.handler(), slot, stack,
                    Math.min(requested, Math.max(0, limit - current)), adapter.connection());
        }
        if (MenuTransferLogic.supportsSophisticatedManualClick(menu, adapter, slot)) {
            return Math.max(0, SophisticatedStorageManualClicks.insert(world, adapter, slot, stack, requested));
        }
        if (MenuTransferLogic.supportsStorageDrawersManualClick(menu, adapter, slot)) {
            return Math.max(0, StorageDrawersManualClicks.insert(world, adapter, slot, stack, requested));
        }
        return MenuInsertionLogic.insertRemoteSlot(menu, adapter.handler(), slot, stack, requested, adapter.connection());
    }

    static long destinationKey(StorageManagerGUIMenu menu, int section, int slot) {
return ((long) section << 32) | (slot & 0xFFFFFFFFL);
    }

    static int findOrAddItemType(StorageManagerGUIMenu menu, List<ItemStack> itemTypes, ItemStack stack) {
int existing = findItemType(menu, itemTypes, stack);
        if (existing >= 0) return existing;
        itemTypes.add(stack.copyWithCount(1));
        return itemTypes.size() - 1;
    }

    static int findItemType(StorageManagerGUIMenu menu, List<ItemStack> itemTypes, ItemStack stack) {
for (int i = 0; i < itemTypes.size(); i++) {
            if (ItemStack.isSameItemSameComponents(itemTypes.get(i), stack)) return i;
        }
        return -1;
    }


    private static InventoryAdapter resolvePreviewAdapter(StorageManagerGUIMenu menu, TerminalConnection connection, Map<UUID, InventoryAdapter> resolved) {
        InventoryAdapter cached = resolved.get(connection.connectionId());
        if (cached != null) return cached;
        InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, connection, true);
        InventoryAdapter adapter = resolution.status() == ConnectionStatus.AVAILABLE ? resolution.adapter() : null;
        if (adapter != null) resolved.put(connection.connectionId(), adapter);
        return adapter;
    }
}