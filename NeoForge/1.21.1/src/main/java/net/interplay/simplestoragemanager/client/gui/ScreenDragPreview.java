package net.interplay.simplestoragemanager.client.gui;

import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.interplay.simplestoragemanager.network.TerminalStorageClickPayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewPayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewRequestPayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;
import net.interplay.simplestoragemanager.logic.TerminalInsertionRules;
import net.interplay.simplestoragemanager.logic.UpgradeSlotRules;
import net.interplay.simplestoragemanager.logic.ManualInsertionRules;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen.*;

/** Responsibilities extracted from {@link StorageManagerGUIScreen}. */
final class ScreenDragPreview {
    private ScreenDragPreview() { }

    static boolean isManualDragStartAllowed(StorageManagerGUIScreen screen, ItemStack carried, boolean startInOriginInventory, boolean startInPlayerInventory) {
        if (carried.isEmpty() || !screen.view.locked()) return true;
        boolean carriedHasOrigin = false;
        for (TerminalViewPayload.OriginTarget origin : screen.view.originTargets()) {
            if (ItemStack.isSameItemSameComponents(origin.item(), carried)) {
                carriedHasOrigin = true;
                break;
            }
        }
        if (!carriedHasOrigin) return true;
        return ManualInsertionRules.isManualDragStartAllowed(screen.view.locked(), carriedHasOrigin, startInOriginInventory, startInPlayerInventory);
    }

    static boolean isPlayerInventoryDragStartSlot(StorageManagerGUIScreen screen, int slotIndex) {
        return slotIndex >= screen.menu().mainInventoryStart && slotIndex < screen.menu().hotbarStart + 9;
    }

    static boolean isCraftingDragStartSlot(StorageManagerGUIScreen screen, int slotIndex) {
        return slotIndex >= screen.menu().craftingGridStart && slotIndex < screen.menu().craftingGridStart + 9;
    }

    static boolean isRemoteDragStartInOrigin(StorageManagerGUIScreen screen, RemoteHit hit) {
        ItemStack carried = screen.menu().getCarried();
        if (carried.isEmpty() || !screen.view.locked()) return true;
        List<TerminalViewPayload.OriginTarget> origins = screen.view.originTargets();
        boolean carriedHasOrigin = false;
        for (TerminalViewPayload.OriginTarget origin : origins) {
            if (ItemStack.isSameItemSameComponents(origin.item(), carried)) {
                carriedHasOrigin = true;
                break;
            }
        }
        if (!carriedHasOrigin) return true;
        UUID hitConnectionId = screen.remoteConnectionIds.get(screen.key(hit.section(), hit.slot()));
        UUID originConnectionId = null;
        for (TerminalViewPayload.OriginTarget origin : origins) {
            if (!ItemStack.isSameItemSameComponents(origin.item(), carried)) continue;
            UUID candidate = screen.remoteConnectionIds.get(screen.key(origin.section(), origin.slot()));
            if (candidate != null) {
                originConnectionId = candidate;
                break;
            }
        }
        return originConnectionId != null && hitConnectionId != null && hitConnectionId.equals(originConnectionId);
    }

    static void clearItemDragState(StorageManagerGUIScreen screen) {
        screen.itemDragButton = -1;
        screen.itemDragShift = false;
        screen.itemDragMoved = false;
        screen.itemDragCreative = false;
        screen.itemDragStartSlot = -1;
        screen.itemDragSlots.clear();
        screen.remoteDragMode = 0;
        screen.remoteDragShift = false;
        screen.remoteDragTargets.clear();
        screen.remoteDragInitialCarried = ItemStack.EMPTY;
    }

    static void beginRemoteDrag(StorageManagerGUIScreen screen, RemoteHit hit, int button, boolean shift, boolean creative) {
        screen.itemDragButton = button;
        screen.itemDragShift = shift;
        screen.itemDragCreative = creative;
        screen.itemDragMoved = false;
        screen.itemDragStartSlot = -1;
        screen.itemDragSlots.clear();
        screen.remoteDragMode = creative ? 2 : button == 1 ? 1 : 0;
        screen.remoteDragShift = shift;
        screen.remoteDragInitialCarried = screen.menu().getCarried().copy();
        screen.remoteDragTargets.clear();
        ScreenDragPreview.addRemoteDragTarget(screen, hit);
        ScreenDragPreview.updateCombinedPreview(screen);
    }

    static void beginStaticDrag(StorageManagerGUIScreen screen, Slot slot, int button, boolean shift, boolean creative) {
        screen.itemDragButton = button;
        screen.itemDragShift = shift;
        screen.itemDragCreative = creative;
        screen.itemDragMoved = false;
        screen.itemDragStartSlot = slot.index;
        screen.itemDragSlots.clear();
        screen.itemDragSlots.add(slot.index);
        screen.remoteDragMode = creative ? 2 : button == 1 ? 1 : 0;
        screen.remoteDragShift = shift;
        screen.remoteDragInitialCarried = screen.menu().getCarried().copy();
        screen.remoteDragTargets.clear();
        ScreenDragPreview.updateCombinedPreview(screen);
    }

    static void addStaticDragTarget(StorageManagerGUIScreen screen, Slot slot) {
        if (screen.itemDragShift && screen.itemDragStartSlot < 0) return;
        if (slot == null || screen.itemDragSlots.size() >= 256 || !screen.itemDragSlots.add(slot.index)) return;
        if (screen.itemDragSlots.size() > 1 || !screen.remoteDragTargets.isEmpty()) screen.itemDragMoved = true;
        ScreenDragPreview.updateCombinedPreview(screen);
        ScreenDragPreview.finishDragWhenCarriedIsEmpty(screen);
    }

    static void updateCombinedPreview(StorageManagerGUIScreen screen) {
        if (!screen.itemDragSlots.isEmpty()) ScreenDragPreview.updateStaticPreview(screen);
        else screen.remotePreviewCarried = screen.remoteDragInitialCarried.copy();
        if (!screen.remoteDragTargets.isEmpty()) ScreenDragPreview.updateRemotePreview(screen);
    }

    static void updateStaticPreview(StorageManagerGUIScreen screen) {
        screen.playerPreviewItems.clear();
        ItemStack remaining = screen.menu().getCarried().copy();
        if (screen.itemDragShift || remaining.isEmpty()) {
            if (screen.itemDragShift) ScreenDragPreview.updateShiftPreview(screen);
            screen.remotePreviewCarried = remaining;
            return;
        }
        Int2ObjectOpenHashMap<ItemStack> working = new Int2ObjectOpenHashMap<>();
        List<Integer> eligible = new ArrayList<>();
        for (int index : screen.itemDragSlots) {
            Slot slot = screen.menu().slots.get(index);
            ItemStack existing = slot.getItem().copy();
            if (!screen.menu().canDragTo(slot) || !slot.mayPlace(remaining)
                    || !existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, remaining)) continue;
            if (!screen.itemDragCreative && remaining.getCount() <= eligible.size()) continue;
            int limit = Math.min(remaining.getMaxStackSize(), slot.getMaxStackSize(remaining));
            if (limit > (existing.isEmpty() ? 0 : existing.getCount())) {
                eligible.add(index);
                working.put(index, existing);
            }
        }
        if (screen.itemDragCreative) {
            if (screen.player.getAbilities().instabuild) {
                for (int index : eligible) {
                    Slot slot = screen.menu().slots.get(index);
                    int count = Math.min(remaining.getCount(), slot.getMaxStackSize(remaining));
                    ItemStack existing = working.get(index);
                    working.put(index, existing.isEmpty() ? remaining.copyWithCount(count)
                            : existing.copyWithCount(Math.max(existing.getCount(), count)));
                }
            }
        } else {
            int amount = screen.itemDragButton == 1 ? 1 : eligible.isEmpty() ? 0 : remaining.getCount() / eligible.size();
            for (int index : eligible) {
                if (remaining.isEmpty() || amount <= 0) break;
                Slot slot = screen.menu().slots.get(index);
                ItemStack existing = working.get(index);
                int currentCount = existing.isEmpty() ? 0 : existing.getCount();
                int limit = Math.min(remaining.getMaxStackSize(), slot.getMaxStackSize(remaining));
                int inserted = Math.min(amount, limit - currentCount);
                if (inserted <= 0) continue;
                working.put(index, existing.isEmpty() ? remaining.copyWithCount(inserted)
                        : existing.copyWithCount(currentCount + inserted));
                remaining.shrink(inserted);
            }
        }
        screen.playerPreviewItems.putAll(working);
        screen.remotePreviewCarried = screen.itemDragCreative ? screen.remoteDragInitialCarried.copy() : remaining;
        ScreenDragPreview.publishVisualPreview(screen);
    }

    static void updateShiftPreview(StorageManagerGUIScreen screen) {
        if (ScreenDragPreview.isUpgradeExtractionShiftDrag(screen)) {
            screen.playerPreviewItems.clear();
            screen.remotePreviewItems.clear();
            ScreenDragPreview.updateUpgradeExtractionPreview(screen);
            ScreenDragPreview.publishVisualPreview(screen);
        }
        screen.latestShiftPreviewRequestId = ++screen.nextShiftPreviewRequestId;
        PacketDistributor.sendToServer(new TerminalShiftDragPreviewRequestPayload(
                screen.latestShiftPreviewRequestId, List.copyOf(screen.itemDragSlots)));
    }

    static boolean isUpgradeExtractionShiftDrag(StorageManagerGUIScreen screen) {
        return screen.itemDragShift && screen.itemDragStartSlot >= screen.menu().upgradeStart
                && screen.itemDragStartSlot < screen.menu().upgradeStart + 3
                && !screen.itemDragSlots.isEmpty()
                && screen.itemDragSlots.stream().allMatch(index ->
                index >= screen.menu().upgradeStart && index < screen.menu().upgradeStart + 3);
    }

    static void updateUpgradeExtractionPreview(StorageManagerGUIScreen screen) {
        boolean hasLevel2 = !screen.menu().slots.get(screen.menu().upgradeStart + UpgradeSlotRules.MIDDLE_SLOT)
                .getItem().isEmpty();
        boolean hasLevel3 = !screen.menu().slots.get(screen.menu().upgradeStart + UpgradeSlotRules.TOP_SLOT)
                .getItem().isEmpty();
        Int2ObjectOpenHashMap<ItemStack> playerStacks = new Int2ObjectOpenHashMap<>();
        Int2ObjectOpenHashMap<ItemStack> originalPlayerStacks = new Int2ObjectOpenHashMap<>();
        for (int index = screen.menu().mainInventoryStart; index < screen.menu().hotbarStart + 9; index++) {
            if (screen.menu().isTerminalSlot(index)) continue;
            ItemStack stack = screen.menu().slots.get(index).getItem().copy();
            playerStacks.put(index, stack);
            originalPlayerStacks.put(index, stack.copy());
        }

        for (int sourceIndex : screen.itemDragSlots) {
            int upgradeSlot = sourceIndex - screen.menu().upgradeStart;
            if (!UpgradeSlotRules.canRemove(upgradeSlot, hasLevel2, hasLevel3)) continue;
            ItemStack source = screen.menu().slots.get(sourceIndex).getItem().copy();
            if (source.isEmpty()) continue;
            ItemStack moving = source.copy();
            for (int pass = 0; pass < 2 && !moving.isEmpty(); pass++) {
                for (int targetIndex = screen.menu().mainInventoryStart;
                     targetIndex < screen.menu().hotbarStart + 9 && !moving.isEmpty(); targetIndex++) {
                    Slot target = screen.menu().slots.get(targetIndex);
                    if (screen.menu().isTerminalSlot(targetIndex) || !target.mayPlace(moving)) continue;
                    ItemStack existing = playerStacks.get(targetIndex);
                    if (pass == 0 && (existing.isEmpty()
                            || !ItemStack.isSameItemSameComponents(existing, moving))) continue;
                    if (pass == 1 && !existing.isEmpty()) continue;
                    int currentCount = existing.isEmpty() ? 0 : existing.getCount();
                    int limit = Math.min(moving.getMaxStackSize(), target.getMaxStackSize(moving));
                    int accepted = Math.min(moving.getCount(), Math.max(0, limit - currentCount));
                    if (accepted <= 0) continue;
                    playerStacks.put(targetIndex, existing.isEmpty()
                            ? moving.copyWithCount(accepted)
                            : existing.copyWithCount(currentCount + accepted));
                    moving.shrink(accepted);
                }
            }
            if (moving.getCount() != source.getCount()) {
                screen.playerPreviewItems.put(sourceIndex, moving);
            }
            if (moving.isEmpty()) {
                if (upgradeSlot == UpgradeSlotRules.TOP_SLOT) hasLevel3 = false;
                if (upgradeSlot == UpgradeSlotRules.MIDDLE_SLOT) hasLevel2 = false;
            }
        }
        for (Map.Entry<Integer, ItemStack> entry : playerStacks.entrySet()) {
            if (!ItemStack.matches(originalPlayerStacks.get(entry.getKey()), entry.getValue())) {
                screen.playerPreviewItems.put(entry.getKey(), entry.getValue());
            }
        }
    }

    static void applyShiftDragPreview(StorageManagerGUIScreen screen, TerminalShiftDragPreviewPayload payload) {
        if ((!screen.itemDragShift && !screen.shiftDragCommitPending)
                || payload.requestId() != screen.latestShiftPreviewRequestId) return;
        screen.appliedShiftPreviewRequestId = payload.requestId();
        // While a shift-drag is still being planned or applied, an incomplete response must not wipe
        // the current preview: the drag keeps moving and the display has to hold a consistent state
        // until the plan for the current drag is known.
        boolean applies = payload.complete() || !(screen.itemDragShift || screen.shiftDragCommitPending);
        if (applies) {
            screen.playerPreviewItems.clear();
            screen.remotePreviewItems.clear();
            screen.visualPlayerPreviewItems.clear();
            screen.visualRemotePreviewItems.clear();
            screen.visualRemotePreviewCarried = null;
        }
        if (payload.complete()) {
            for (TerminalShiftDragPreviewPayload.RemoteResult destination : payload.destinations()) {
                long slotKey = screen.key(destination.section(), destination.slot());
                if (!destination.connectionId().equals(screen.remoteConnectionIds.get(slotKey))
                        || destination.storageSlot() != screen.remoteStorageSlots.getOrDefault(slotKey, -1)) {
                    ScreenDragPreview.cancelPendingShiftDrag(screen);
                    screen.requestView(screen.view.scrollOffset());
                    return;
                }
            }
            for (TerminalShiftDragPreviewPayload.SourceResult source : payload.sources()) {
                if (source.menuSlot() >= 0 && source.menuSlot() < screen.menu().slots.size()) {
                    screen.playerPreviewItems.put(source.menuSlot(), source.remaining());
                }
            }
            for (TerminalShiftDragPreviewPayload.PlayerResult destination : payload.playerDestinations()) {
                if (destination.menuSlot() >= 0 && destination.menuSlot() < screen.menu().slots.size()) {
                    screen.playerPreviewItems.put(destination.menuSlot(), destination.stack());
                }
            }
            for (TerminalShiftDragPreviewPayload.RemoteResult destination : payload.destinations()) {
                screen.remotePreviewItems.put(screen.key(destination.section(), destination.slot()), destination.stack());
            }
            ScreenDragPreview.publishVisualPreview(screen);
        }
        if (screen.shiftDragCommitPending) {
            ScreenDragPreview.sendShiftDragCommit(screen);
        }
    }

    static void finishItemDrag(StorageManagerGUIScreen screen) {
        boolean shiftOperation = screen.itemDragShift
                && (!screen.itemDragSlots.isEmpty() || !screen.remoteDragTargets.isEmpty());
        if (shiftOperation && screen.pendingOperationSequence == 0) {
            screen.pendingOperationSequence = ++screen.nextOperationSequence;
        }
        if (shiftOperation && !(ScreenDragPreview.isUpgradeExtractionShiftDrag(screen) && screen.itemDragMoved) && !screen.itemDragSlots.isEmpty()
                && screen.appliedShiftPreviewRequestId != screen.latestShiftPreviewRequestId) {
            screen.shiftDragCommitPending = true;
            screen.itemDragButton = -1;
            return;
        }
        if (!screen.itemDragSlots.isEmpty() && screen.itemDragShift) {
            ScreenDragPreview.sendShiftDragCommit(screen);
        } else if (!screen.itemDragSlots.isEmpty() && !screen.itemDragCreative && screen.itemDragMoved) {
            int type = screen.remoteDragMode;
            screen.mc().gameMode.handleInventoryMouseClick(screen.menu().containerId, -999,
                    net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(0, type),
                    net.minecraft.world.inventory.ClickType.QUICK_CRAFT, screen.player);
            for (int slotIndex : screen.itemDragSlots) {
                screen.mc().gameMode.handleInventoryMouseClick(screen.menu().containerId, slotIndex,
                        net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(1, type),
                        net.minecraft.world.inventory.ClickType.QUICK_CRAFT, screen.player);
            }
            screen.mc().gameMode.handleInventoryMouseClick(screen.menu().containerId, -999,
                    net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(2, type),
                    net.minecraft.world.inventory.ClickType.QUICK_CRAFT, screen.player);
        } else if (!screen.itemDragSlots.isEmpty() && !screen.itemDragMoved && screen.itemDragStartSlot >= 0) {
            screen.mc().gameMode.handleInventoryMouseClick(screen.menu().containerId, screen.itemDragStartSlot,
                    screen.itemDragCreative ? screen.itemDragButton : screen.itemDragButton == 1 ? 1 : 0,
                    screen.itemDragShift ? net.minecraft.world.inventory.ClickType.QUICK_MOVE
                            : screen.itemDragCreative ? net.minecraft.world.inventory.ClickType.CLONE
                            : net.minecraft.world.inventory.ClickType.PICKUP,
                    screen.player);
        }
        boolean hasRemoteTargets = !screen.remoteDragTargets.isEmpty();
        if (screen.itemDragCreative && (hasRemoteTargets || !screen.itemDragSlots.isEmpty())) {
            if (screen.itemDragMoved) {
                TerminalStorageClickPayload.SlotTarget first = hasRemoteTargets
                        ? screen.remoteDragTargets.get(0) : new TerminalStorageClickPayload.SlotTarget(-1, -1);
                PacketDistributor.sendToServer(new TerminalStorageClickPayload(first.section(), first.slot(), 2,
                        false, List.copyOf(screen.remoteDragTargets), List.copyOf(screen.itemDragSlots)));
            } else if (hasRemoteTargets) {
                TerminalStorageClickPayload.SlotTarget target = screen.remoteDragTargets.get(0);
                PacketDistributor.sendToServer(new TerminalStorageClickPayload(
                        target.section(), target.slot(), 2, false));
            }
        } else if (hasRemoteTargets) {
            TerminalStorageClickPayload.SlotTarget first = screen.remoteDragTargets.get(0);
            boolean sendBatch = screen.itemDragMoved || screen.remoteDragShift;
            PacketDistributor.sendToServer(sendBatch
                    ? new TerminalStorageClickPayload(first.section(), first.slot(), screen.remoteDragMode,
                            screen.remoteDragShift, List.copyOf(screen.remoteDragTargets), List.of(),
                            screen.remoteDragShift ? screen.pendingOperationSequence : 0)
                    : new TerminalStorageClickPayload(first.section(), first.slot(), screen.remoteDragMode, false));
        }
        screen.itemDragButton = -1;
        screen.itemDragShift = false;
        screen.itemDragMoved = false;
        screen.itemDragCreative = false;
        screen.itemDragStartSlot = -1;
        screen.itemDragSlots.clear();
        screen.remoteDragMode = 0;
        screen.remoteDragShift = false;
        screen.remoteDragTargets.clear();
        screen.remoteDragInitialCarried = ItemStack.EMPTY;
        if (!hasRemoteTargets && !shiftOperation) ScreenDragPreview.clearRemotePreview(screen);
    }

    static void sendShiftDragCommit(StorageManagerGUIScreen screen) {
        PacketDistributor.sendToServer(new TerminalStorageClickPayload(-1, -1, 0, true,
                List.of(), List.copyOf(screen.itemDragSlots), screen.pendingOperationSequence,
                ScreenDragPreview.isUpgradeExtractionShiftDrag(screen) && screen.itemDragMoved ? 0 : screen.latestShiftPreviewRequestId));
        screen.shiftDragCommitPending = false;
        screen.itemDragButton = -1;
        screen.itemDragShift = false;
        screen.itemDragMoved = false;
        screen.itemDragCreative = false;
        screen.itemDragStartSlot = -1;
        screen.itemDragSlots.clear();
        screen.remoteDragMode = 0;
        screen.remoteDragShift = false;
        screen.remoteDragTargets.clear();
        screen.remoteDragInitialCarried = ItemStack.EMPTY;
    }

    static void cancelPendingShiftDrag(StorageManagerGUIScreen screen) {
        screen.shiftDragCommitPending = false;
        screen.pendingOperationSequence = 0;
        screen.itemDragButton = -1;
        screen.itemDragShift = false;
        screen.itemDragMoved = false;
        screen.itemDragCreative = false;
        screen.itemDragStartSlot = -1;
        screen.itemDragSlots.clear();
        screen.remoteDragMode = 0;
        screen.remoteDragShift = false;
        screen.remoteDragTargets.clear();
        screen.remoteDragInitialCarried = ItemStack.EMPTY;
        ScreenDragPreview.clearRemotePreview(screen);
    }

    static void addRemoteDragTarget(StorageManagerGUIScreen screen, RemoteHit hit) {
        if (screen.itemDragShift && screen.itemDragStartSlot >= 0) return;
        if (hit == null || screen.remoteDragTargets.size() >= 256) return;
        TerminalStorageClickPayload.SlotTarget target =
                new TerminalStorageClickPayload.SlotTarget(hit.section(), hit.slot());
        if (!screen.remoteDragTargets.contains(target)) {
            if (!screen.remoteDragTargets.isEmpty() || !screen.itemDragSlots.isEmpty()) screen.itemDragMoved = true;
            screen.remoteDragTargets.add(target);
            ScreenDragPreview.updateCombinedPreview(screen);
            ScreenDragPreview.finishDragWhenCarriedIsEmpty(screen);
        }
    }

    static void finishDragWhenCarriedIsEmpty(StorageManagerGUIScreen screen) {
        if (!screen.itemDragMoved || screen.itemDragShift || screen.itemDragCreative
                || screen.remotePreviewCarried == null || !screen.remotePreviewCarried.isEmpty()) return;
        if (screen.itemDragButton == 1 || screen.itemDragButton == 0
                && ScreenDragPreview.eligibleDragSlotCount(screen) >= screen.remoteDragInitialCarried.getCount()) ScreenDragPreview.finishItemDrag(screen);
    }

    static int eligibleDragSlotCount(StorageManagerGUIScreen screen) {
        int eligible = 0;
        ItemStack carried = screen.remoteDragInitialCarried;
        for (int index : screen.itemDragSlots) {
            Slot slot = screen.menu().slots.get(index);
            ItemStack existing = slot.getItem();
            if (screen.menu().canDragTo(slot) && slot.mayPlace(carried)
                    && (existing.isEmpty() || ItemStack.isSameItemSameComponents(existing, carried))
                    && slot.getMaxStackSize(carried) > (existing.isEmpty() ? 0 : existing.getCount())) {
                eligible++;
            }
        }
        for (TerminalStorageClickPayload.SlotTarget target : screen.remoteDragTargets) {
            long slotKey = screen.key(target.section(), target.slot());
            ItemStack existing = screen.remoteItems.getOrDefault(slotKey, ItemStack.EMPTY);
            if ((existing.isEmpty() || ItemStack.isSameItemSameComponents(existing, carried))
                    && screen.remoteSlotLimit(slotKey, carried) > (existing.isEmpty() ? 0 : existing.getCount())) {
                eligible++;
            }
        }
        return eligible;
    }

    static void updateRemotePreview(StorageManagerGUIScreen screen) {
        screen.remotePreviewItems.clear();
        ItemStack remaining = screen.itemDragSlots.isEmpty()
                ? screen.remoteDragInitialCarried.copy()
                : screen.remotePreviewCarried == null ? screen.remoteDragInitialCarried.copy() : screen.remotePreviewCarried.copy();
        if (screen.remoteDragShift) {
            screen.playerPreviewItems.clear();
            for (int index = screen.menu().mainInventoryStart; index < screen.menu().hotbarStart + 9; index++) {
                screen.playerPreviewItems.put(index, screen.menu().slots.get(index).getItem().copy());
            }
            for (TerminalStorageClickPayload.SlotTarget target : screen.remoteDragTargets) {
                long slotKey = screen.key(target.section(), target.slot());
                ItemStack source = screen.remoteItems.getOrDefault(slotKey, ItemStack.EMPTY).copy();
                if (source.isEmpty()) continue;
                int requested = TerminalInsertionRules.shiftExtractionCount(source.getCount(),
                        source.getMaxStackSize());
                ItemStack moving = source.copyWithCount(requested);
                ScreenDragPreview.insertPreviewIntoPlayerInventory(screen, moving);
                source.shrink(requested - moving.getCount());
                screen.remotePreviewItems.put(slotKey, source);
            }
            screen.remotePreviewCarried = ItemStack.EMPTY;
            ScreenDragPreview.publishVisualPreview(screen);
            return;
        }
        List<TerminalStorageClickPayload.SlotTarget> eligible = new ArrayList<>();
        Long2ObjectOpenHashMap<ItemStack> working = new Long2ObjectOpenHashMap<>();
        for (TerminalStorageClickPayload.SlotTarget target : screen.remoteDragTargets) {
            long slotKey = screen.key(target.section(), target.slot());
            ItemStack existing = screen.remoteItems.getOrDefault(slotKey, ItemStack.EMPTY).copy();
            if (!existing.isEmpty() && (remaining.isEmpty()
                    || !ItemStack.isSameItemSameComponents(existing, remaining))) continue;
            if (!remaining.isEmpty() && existing.getCount() >= screen.remoteSlotLimit(slotKey, remaining)) continue;
            eligible.add(target);
            working.put(slotKey, existing);
        }

        if (remaining.isEmpty()) return;
        if (screen.remoteDragMode == 2 && screen.player.getAbilities().instabuild) {
            for (TerminalStorageClickPayload.SlotTarget target : eligible) {
                long slotKey = screen.key(target.section(), target.slot());
                ItemStack existing = working.get(slotKey);
                int limit = screen.remoteSlotLimit(slotKey, remaining);
                int count = Math.min(remaining.getCount(), limit);
                if (count <= 0) continue;
                if (existing.isEmpty()) {
                    working.put(slotKey, remaining.copyWithCount(count));
                } else {
                    working.put(slotKey, existing.copyWithCount(Math.max(existing.getCount(), count)));
                }
            }
        } else {
            int amount = screen.remoteDragMode == 1 ? 1 : eligible.isEmpty() ? 0 : remaining.getCount() / eligible.size();
            for (TerminalStorageClickPayload.SlotTarget target : eligible) {
                if (remaining.isEmpty() || amount <= 0) break;
                long slotKey = screen.key(target.section(), target.slot());
                ItemStack existing = working.get(slotKey);
                int currentCount = existing.isEmpty() ? 0 : existing.getCount();
                int inserted = Math.min(amount, screen.remoteSlotLimit(slotKey, remaining) - currentCount);
                if (inserted <= 0) continue;
                working.put(slotKey, existing.isEmpty() ? remaining.copyWithCount(inserted)
                        : existing.copyWithCount(currentCount + inserted));
                remaining.shrink(inserted);
            }
        }
        screen.remotePreviewItems.putAll(working);
        screen.remotePreviewCarried = screen.remoteDragMode == 2 ? screen.remoteDragInitialCarried.copy() : remaining;
        ScreenDragPreview.publishVisualPreview(screen);
    }

    static void insertPreviewIntoPlayerInventory(StorageManagerGUIScreen screen, ItemStack moving) {
        for (int pass = 0; pass < 2 && !moving.isEmpty(); pass++) {
            for (int index = screen.menu().mainInventoryStart; index < screen.menu().hotbarStart + 9 && !moving.isEmpty(); index++) {
                Slot slot = screen.menu().slots.get(index);
                if (screen.menu().isTerminalSlot(index) || !slot.mayPlace(moving)) continue;
                ItemStack current = screen.playerPreviewItems.get(index);
                if (pass == 0 && (current.isEmpty() || !ItemStack.isSameItemSameComponents(current, moving))) continue;
                if (pass == 1 && !current.isEmpty()) continue;
                int limit = Math.min(moving.getMaxStackSize(), slot.getMaxStackSize(moving));
                int available = limit - (current.isEmpty() ? 0 : current.getCount());
                int count = Math.min(moving.getCount(), available);
                if (count <= 0) continue;
                screen.playerPreviewItems.put(index, current.isEmpty() ? moving.copyWithCount(count)
                        : current.copyWithCount(current.getCount() + count));
                moving.shrink(count);
            }
        }
    }

    static void clearRemotePreview(StorageManagerGUIScreen screen) {
        screen.remotePreviewItems.clear();
        screen.playerPreviewItems.clear();
        screen.remotePreviewCarried = null;
        ScreenDragPreview.clearVisualPreview(screen);
    }

    static void publishVisualPreview(StorageManagerGUIScreen screen) {
        screen.visualPlayerPreviewItems.clear();
        screen.visualPlayerPreviewItems.putAll(screen.playerPreviewItems);
        screen.visualRemotePreviewItems.clear();
        screen.visualRemotePreviewItems.putAll(screen.remotePreviewItems);
        screen.visualRemotePreviewCarried = screen.remotePreviewCarried;
    }

    static void clearVisualPreview(StorageManagerGUIScreen screen) {
        screen.visualPlayerPreviewItems.clear();
        screen.visualRemotePreviewItems.clear();
        screen.visualRemotePreviewCarried = null;
    }

}
