package net.interplay.simplestoragemanager.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.network.chat.Component;
import net.interplay.simplestoragemanager.network.TerminalConnectionStatusPayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

/** Responsibilities extracted from {@link StorageManagerGUIScreen} (NeoForge 1.21.11 port). */
final class ScreenViewState {
    private ScreenViewState() { }

    static void setSectionLabel(StorageManagerGUIScreen screen, int sectionIndex, Component label) {
        TerminalViewPayload view = screen.view;
        if (view.sections().isEmpty()) return;
        if (sectionIndex < 0 || sectionIndex >= view.sections().size()) return;
        List<TerminalViewPayload.Section> sections = new ArrayList<>(view.sections());
        TerminalViewPayload.Section current = sections.get(sectionIndex);
        sections.set(sectionIndex, new TerminalViewPayload.Section(label, current.coordinate(), current.status(),
                current.slotCount(), current.filterItems(), current.filterMode(), current.searchResults()));
        screen.view = new TerminalViewPayload(view.big(), view.scrollOffset(), view.maxScroll(), sections,
                view.visibleSlots(), view.notices(), view.locked(), view.originTargets(), view.operationSequence(),
                view.playerSlots(), view.canMutateInventories(), view.advanced(), view.ownerName());
        screen.layoutRevision++;
    }

    static void applyView(StorageManagerGUIScreen screen, TerminalViewPayload payload) {
        if (payload.operationSequence() < screen.lastAppliedOperationSequence) {
            return;
        }
        if (screen.pendingOperationSequence > 0 && payload.operationSequence() == screen.pendingOperationSequence
                && payload.playerSlots().isEmpty()) {
            return;
        }
        if (screen.itemDragShift || screen.shiftDragCommitPending) {
            ScreenDragPreview.cancelPendingShiftDrag(screen);
        }
        screen.view = payload;
        screen.lastAppliedOperationSequence = Math.max(screen.lastAppliedOperationSequence, payload.operationSequence());
        screen.layoutRevision++;
        screen.remoteItems.clear();
        screen.remoteSlotLimits.clear();
        screen.remoteConnectionIds.clear();
        screen.remoteStorageSlots.clear();
        for (TerminalViewPayload.VisibleSlot slot : payload.visibleSlots()) {
            long slotKey = screen.key(slot.section(), slot.slot());
            screen.remoteItems.put(slotKey, slot.stack());
            screen.remoteSlotLimits.put(slotKey, slot.slotLimit());
            screen.remoteConnectionIds.put(slotKey, slot.connectionId());
            screen.remoteStorageSlots.put(slotKey, slot.storageSlot());
        }
        applyOriginSlotLimits(screen, payload);
        StorageManagerGUIMenu menu = screen.menu();
        if (screen.pendingOperationSequence > 0 && !screen.shiftDragCommitPending
                && payload.operationSequence() <= screen.lastAppliedOperationSequence && payload.playerSlots().isEmpty()) {
            screen.pendingOperationSequence = 0;
        }
        if (screen.pendingOperationSequence > 0 && payload.operationSequence() >= screen.pendingOperationSequence
                && !payload.playerSlots().isEmpty()) {
            for (TerminalViewPayload.PlayerSlot slot : payload.playerSlots()) {
                if (slot.slot() >= 0 && slot.slot() < menu.slots.size()) {
                    menu.slots.get(slot.slot()).set(slot.stack());
                }
            }
            screen.pendingOperationSequence = 0;
            ScreenDragPreview.clearRemotePreview(screen);
        } else if (screen.pendingOperationSequence == 0 && screen.itemDragButton < 0) {
            ScreenDragPreview.clearRemotePreview(screen);
        }
    }

    static void applyOriginSlotLimits(StorageManagerGUIScreen screen, TerminalViewPayload payload) {
        for (TerminalViewPayload.OriginTarget target : payload.originTargets()) {
            if (target.section() >= 0 && target.slot() >= 0 && target.slotLimit() > 0) {
                screen.remoteSlotLimits.put(screen.key(target.section(), target.slot()), target.slotLimit());
            }
        }
    }

    static void applyConnectionStatus(StorageManagerGUIScreen screen, TerminalConnectionStatusPayload payload) {
        if (screen.itemDragShift || screen.shiftDragCommitPending) {
            ScreenDragPreview.cancelPendingShiftDrag(screen);
        }
        TerminalViewPayload view = screen.view;
        int sectionIndex = payload.section();
        if (sectionIndex < 0 || sectionIndex >= view.sections().size()) {
            if (payload.refreshView()) screen.requestView(view.scrollOffset());
            return;
        }
        List<TerminalViewPayload.Section> sections = new ArrayList<>(view.sections());
        TerminalViewPayload.Section current = sections.get(sectionIndex);
        sections.set(sectionIndex, new TerminalViewPayload.Section(payload.label(), current.coordinate(),
                payload.status(), current.slotCount(), current.filterItems(), current.filterMode(),
                current.searchResults()));
        List<TerminalViewPayload.VisibleSlot> visibleSlots = new ArrayList<>();
        for (TerminalViewPayload.VisibleSlot slot : view.visibleSlots()) {
            if (slot.section() != sectionIndex) visibleSlots.add(slot);
        }
        visibleSlots.addAll(payload.visibleSlots());
        screen.view = new TerminalViewPayload(view.big(), view.scrollOffset(), view.maxScroll(),
                sections, visibleSlots, view.notices(), view.locked(), view.originTargets(),
                view.operationSequence(), view.playerSlots(), view.canMutateInventories(),
                view.advanced(), view.ownerName());
        screen.layoutRevision++;
        Long2ObjectOpenHashMap<net.minecraft.world.item.ItemStack> remoteItems = screen.remoteItems;
        Long2IntOpenHashMap remoteSlotLimits = screen.remoteSlotLimits;
        Long2ObjectOpenHashMap<UUID> remoteConnectionIds = screen.remoteConnectionIds;
        Long2IntOpenHashMap remoteStorageSlots = screen.remoteStorageSlots;
        remoteItems.keySet().removeIf(key -> (int) (key >> 32) == sectionIndex);
        remoteSlotLimits.keySet().removeIf(key -> (int) (key >> 32) == sectionIndex);
        remoteConnectionIds.keySet().removeIf(key -> (int) (key >> 32) == sectionIndex);
        remoteStorageSlots.keySet().removeIf(key -> (int) (key >> 32) == sectionIndex);
        for (TerminalViewPayload.VisibleSlot slot : payload.visibleSlots()) {
            long slotKey = screen.key(slot.section(), slot.slot());
            remoteItems.put(slotKey, slot.stack());
            remoteSlotLimits.put(slotKey, slot.slotLimit());
            remoteConnectionIds.put(slotKey, slot.connectionId());
            remoteStorageSlots.put(slotKey, slot.storageSlot());
        }
        applyOriginSlotLimits(screen, screen.view);
        if (payload.refreshView()) screen.requestView(screen.view.scrollOffset());
    }

}
