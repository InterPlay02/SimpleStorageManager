package net.interplay.simplestoragemanager.client.gui;

import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.interplay.simplestoragemanager.network.ModMessages;
import net.interplay.simplestoragemanager.network.TerminalNoticeDismissPayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Hit-tests shared with the recipe viewers (JEI/REI/EMI) and with manual clicks. */
final class ScreenHover {
    private ScreenHover() {
    }

    static List<StorageManagerGUIScreen.ClientLayoutEntry> layoutEntries(StorageManagerGUIScreen screen) {
        if (screen.cachedLayoutEntries != null && screen.cachedLayoutRevision == screen.layoutRevision) {
            return screen.cachedLayoutEntries;
        }
        List<TerminalViewPayload.Notice> notices = new ArrayList<>(screen.view.notices());
        notices.sort(Comparator.comparingInt(TerminalViewPayload.Notice::sectionIndex));
        List<StorageManagerGUIScreen.ClientLayoutEntry> entries = new ArrayList<>();
        int noticeIndex = 0;
        for (int sectionIndex = 0; sectionIndex < screen.view.sections().size(); sectionIndex++) {
            while (noticeIndex < notices.size()
                    && notices.get(noticeIndex).sectionIndex() <= sectionIndex) {
                entries.add(StorageManagerGUIScreen.ClientLayoutEntry.notice(notices.get(noticeIndex++)));
            }
            entries.add(StorageManagerGUIScreen.ClientLayoutEntry.section(
                    sectionIndex, screen.view.sections().get(sectionIndex)));
        }
        while (noticeIndex < notices.size()) {
            entries.add(StorageManagerGUIScreen.ClientLayoutEntry.notice(notices.get(noticeIndex++)));
        }
        screen.cachedLayoutEntries = entries;
        screen.cachedLayoutRevision = screen.layoutRevision;
        return entries;
    }

    static TerminalHoverHit.Context hoverContext(StorageManagerGUIScreen screen) {
        return new TerminalHoverHit.Context(screen.variant, screen.view, screen.visualRemotePreviewItems,
                screen.remoteItems, screen.menu(), screen.left(), screen.top());
    }

    /**
     * Returns the menu slot at the given screen-relative coordinates, checking only the crafting
     * grid and the player's personal inventory (main + hotbar). Remote inventory sections are not
     * real menu slots and are intentionally excluded. Used by EMI's stack provider so that
     * shortcut keys (R/U) can resolve the hovered item without requiring a prior click.
     */
    static Slot getSlotAtRelative(StorageManagerGUIScreen screen, double x, double y) {
        TerminalScreenLayout.Point craftOrigin = screen.variant.craftOrigin();
        if (x >= craftOrigin.x() && x < craftOrigin.x() + 54
                && y >= craftOrigin.y() && y < craftOrigin.y() + 54) {
            int column = (int) ((x - craftOrigin.x()) / 18);
            int row = (int) ((y - craftOrigin.y()) / 18);
            if (column >= 0 && column < 3 && row >= 0 && row < 3) {
                return screen.menu().slots.get(screen.menu().craftingGridStart + row * 3 + column);
            }
        }
        TerminalScreenLayout.Point invOrigin = screen.variant.inventoryOrigin();
        if (x >= invOrigin.x() && x < invOrigin.x() + 162
                && y >= invOrigin.y() && y < invOrigin.y() + 54) {
            int column = (int) ((x - invOrigin.x()) / 18);
            int row = (int) ((y - invOrigin.y()) / 18);
            if (column >= 0 && column < 9 && row >= 0 && row < 3) {
                return screen.menu().slots.get(screen.menu().mainInventoryStart + row * 9 + column);
            }
        }
        TerminalScreenLayout.Point hotbarOrigin = screen.variant.hotbarOrigin();
        if (x >= hotbarOrigin.x() && x < hotbarOrigin.x() + 162
                && y >= hotbarOrigin.y() && y < hotbarOrigin.y() + 18) {
            int column = (int) ((x - hotbarOrigin.x()) / 18);
            if (column >= 0 && column < 9) {
                return screen.menu().slots.get(screen.menu().hotbarStart + column);
            }
        }
        return null;
    }

    static ItemStack getHoveredItem(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        return TerminalHoverHit.hovered(hoverContext(screen), mouseX, mouseY).stack();
    }

    static Rect2i getHoveredSlotRect(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        return TerminalHoverHit.hovered(hoverContext(screen), mouseX, mouseY).slotRect();
    }

    static StorageManagerGUIScreen.RemoteHit remoteHitAt(StorageManagerGUIScreen screen,
                                                         double mouseX, double mouseY) {
        TerminalScreenLayout.Rect area = screen.variant.contentArea();
        if (!screen.isInside(area, mouseX, mouseY)) return null;
        double x = mouseX - screen.left();
        double y = mouseY - screen.top();
        int cursor = area.top() + 2 - screen.view.scrollOffset();
        for (StorageManagerGUIScreen.ClientLayoutEntry entry : layoutEntries(screen)) {
            if (entry.notice() != null) {
                cursor += screen.sectionHeight(entry.notice().slotCount());
                continue;
            }
            TerminalViewPayload.Section section = entry.section();
            int slotY = cursor + 12;
            for (int slot = 0; slot < section.slotCount(); slot++) {
                int slotX = area.left() + (slot % 9) * StorageManagerGUIScreen.SLOT_SIZE;
                int currentY = slotY + (slot / 9) * StorageManagerGUIScreen.SLOT_SIZE;
                if (x >= slotX && x < slotX + StorageManagerGUIScreen.SLOT_SIZE
                        && y >= currentY && y < currentY + StorageManagerGUIScreen.SLOT_SIZE) {
                    long slotKey = screen.key(entry.sectionIndex(), slot);
                    return new StorageManagerGUIScreen.RemoteHit(entry.sectionIndex(), slot,
                            screen.visualRemotePreviewItems.getOrDefault(slotKey,
                                    screen.remoteItems.getOrDefault(slotKey, ItemStack.EMPTY)));
                }
            }
            cursor += screen.sectionHeight(section.slotCount());
        }
        return null;
    }

    static boolean clickNotice(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        int cursor = screen.variant.contentArea().top() + 2 - screen.view.scrollOffset();
        for (StorageManagerGUIScreen.ClientLayoutEntry entry : layoutEntries(screen)) {
            if (entry.notice() != null) {
                int bottom = cursor + screen.sectionHeight(entry.notice().slotCount()) - 4;
                int crossX = screen.variant.contentArea().right() - 9;
                int crossY = cursor + 2;
                if (mouseX >= screen.left() + crossX && mouseX < screen.left() + crossX + 7
                        && mouseY >= screen.top() + crossY && mouseY < screen.top() + crossY + 7) {
                    TerminalViewPayload.Notice notice = entry.notice();
                    ModMessages.sendToServer(new TerminalNoticeDismissPayload(notice.dimension(), notice.pos()));
                    return true;
                }
                cursor = bottom + 4;
                continue;
            }
            cursor += screen.sectionHeight(entry.section().slotCount());
        }
        return false;
    }

    static Slot staticSlotAt(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        double x = mouseX - screen.left();
        double y = mouseY - screen.top();
        if (screen.pointHit(screen.variant.result(), x, y)) return screen.menu().slots.get(screen.menu().craftingResultIndex);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                TerminalScreenLayout.Point point = new TerminalScreenLayout.Point(
                        screen.variant.craftOrigin().x() + column * StorageManagerGUIScreen.SLOT_SIZE,
                        screen.variant.craftOrigin().y() + row * StorageManagerGUIScreen.SLOT_SIZE);
                if (screen.pointHit(point, x, y)) {
                    return screen.menu().slots.get(screen.menu().craftingGridStart + row * 3 + column);
                }
            }
        }
        for (int i = 0; i < 4; i++) {
            if (screen.pointHit(screen.variant.armor()[i], x, y)) return screen.menu().slots.get(screen.menu().armorStart + i);
        }
        if (screen.pointHit(screen.variant.offhand(), x, y)) return screen.menu().slots.get(screen.menu().offhandIndex);
        if (screen.pointHit(screen.variant.upgrade3(), x, y)) return screen.menu().slots.get(screen.menu().upgradeStart);
        if (screen.pointHit(screen.variant.upgrade2(), x, y)) return screen.menu().slots.get(screen.menu().upgradeStart + 1);
        if (screen.pointHit(screen.variant.upgrade1(), x, y)) return screen.menu().slots.get(screen.menu().upgradeStart + 2);
        for (int row = 0; row < 3; row++) for (int column = 0; column < 9; column++) {
            TerminalScreenLayout.Point point = new TerminalScreenLayout.Point(
                    screen.variant.inventoryOrigin().x() + column * 18,
                    screen.variant.inventoryOrigin().y() + row * 18);
            if (screen.pointHit(point, x, y)) {
                return screen.menu().slots.get(screen.menu().mainInventoryStart + row * 9 + column);
            }
        }
        for (int column = 0; column < 9; column++) {
            TerminalScreenLayout.Point point = new TerminalScreenLayout.Point(
                    screen.variant.hotbarOrigin().x() + column * 18, screen.variant.hotbarOrigin().y());
            if (screen.pointHit(point, x, y)) return screen.menu().slots.get(screen.menu().hotbarStart + column);
        }
        return null;
    }
}
