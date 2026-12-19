package net.interplay.simplestoragemanager.client.gui;

import net.minecraft.network.chat.Component;
import net.interplay.simplestoragemanager.network.TerminalConnectionStatusPayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;


import java.util.ArrayList;
import java.util.List;

import static net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen.*;

/** Responsibilities extracted from {@link StorageManagerGUIScreen}. */
final class ScreenViewState {
    private ScreenViewState() { }

    static void setSectionLabel(StorageManagerGUIScreen screen, int sectionIndex, Component label) {
        if (screen.view.sections().isEmpty()) return;
        if (sectionIndex < 0 || sectionIndex >= screen.view.sections().size()) return;
        List<TerminalViewPayload.Section> sections = new ArrayList<>(screen.view.sections());
        TerminalViewPayload.Section current = sections.get(sectionIndex);
        sections.set(sectionIndex, new TerminalViewPayload.Section(label, current.coordinate(), current.status(),
                current.slotCount(), current.filterItems(), current.filterMode(), current.searchResults()));
        screen.view = new TerminalViewPayload(screen.view.big(), screen.view.scrollOffset(), screen.view.maxScroll(), sections,
                screen.view.visibleSlots(), screen.view.notices(), screen.view.locked(), screen.view.originTargets(), screen.view.operationSequence(),
                screen.view.playerSlots(), screen.view.canMutateInventories(), screen.view.advanced(), screen.view.ownerName());
        screen.layoutRevision++;
    }

    static void applyView(StorageManagerGUIScreen screen, TerminalViewPayload payload) {
        if (payload.operationSequence() < screen.pendingOperationSequence
                || payload.operationSequence() < screen.lastAppliedOperationSequence) return;
        if (screen.pendingOperationSequence > 0 && payload.operationSequence() == screen.pendingOperationSequence
                && payload.playerSlots().isEmpty()) return;
        if (screen.itemDragShift || screen.shiftDragCommitPending) ScreenDragPreview.cancelPendingShiftDrag(screen);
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
        ScreenViewState.applyOriginSlotLimits(screen, payload);
        if (screen.pendingOperationSequence > 0 && payload.operationSequence() >= screen.pendingOperationSequence
                && !payload.playerSlots().isEmpty()) {
            for (TerminalViewPayload.PlayerSlot slot : payload.playerSlots()) {
                if (slot.slot() >= 0 && slot.slot() < screen.menu().slots.size()) {
                    screen.menu().slots.get(slot.slot()).set(slot.stack());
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
        if (screen.itemDragShift || screen.shiftDragCommitPending) ScreenDragPreview.cancelPendingShiftDrag(screen);
        int sectionIndex = payload.section();
        if (sectionIndex < 0 || sectionIndex >= screen.view.sections().size()) {
            if (payload.refreshView()) screen.requestView(screen.view.scrollOffset());
            return;
        }
        List<TerminalViewPayload.Section> sections = new ArrayList<>(screen.view.sections());
        TerminalViewPayload.Section current = sections.get(sectionIndex);
        sections.set(sectionIndex, new TerminalViewPayload.Section(payload.label(), current.coordinate(),
                payload.status(), current.slotCount(), current.filterItems(), current.filterMode()));
        List<TerminalViewPayload.VisibleSlot> visibleSlots = new ArrayList<>();
        for (TerminalViewPayload.VisibleSlot slot : screen.view.visibleSlots()) {
            if (slot.section() != sectionIndex) visibleSlots.add(slot);
        }
        visibleSlots.addAll(payload.visibleSlots());
        screen.view = new TerminalViewPayload(screen.view.big(), screen.view.scrollOffset(), screen.view.maxScroll(),
                sections, visibleSlots, screen.view.notices(), screen.view.locked(), screen.view.originTargets(),
                screen.view.operationSequence(), screen.view.playerSlots(), screen.view.canMutateInventories(),
                screen.view.advanced(), screen.view.ownerName());
        screen.layoutRevision++;
        screen.remoteItems.keySet().removeIf(key -> (int) (key >> 32) == sectionIndex);
        screen.remoteSlotLimits.keySet().removeIf(key -> (int) (key >> 32) == sectionIndex);
        screen.remoteConnectionIds.keySet().removeIf(key -> (int) (key >> 32) == sectionIndex);
        screen.remoteStorageSlots.keySet().removeIf(key -> (int) (key >> 32) == sectionIndex);
        for (TerminalViewPayload.VisibleSlot slot : payload.visibleSlots()) {
            long slotKey = screen.key(slot.section(), slot.slot());
            screen.remoteItems.put(slotKey, slot.stack());
            screen.remoteSlotLimits.put(slotKey, slot.slotLimit());
            screen.remoteConnectionIds.put(slotKey, slot.connectionId());
            screen.remoteStorageSlots.put(slotKey, slot.storageSlot());
        }
        ScreenViewState.applyOriginSlotLimits(screen, screen.view);
        if (payload.refreshView()) screen.requestView(screen.view.scrollOffset());
    }

}
