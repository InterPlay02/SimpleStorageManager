package net.interplay.simplestoragemanager.client.gui;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.config.SimplestoragemanagerConfig;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModScreens;
import net.interplay.simplestoragemanager.logic.InventoryFilterLogic;
import net.interplay.simplestoragemanager.logic.ManualInsertionRules;
import net.interplay.simplestoragemanager.logic.TerminalInsertionRules;
import net.interplay.simplestoragemanager.logic.TerminalScaleChoice;
import net.interplay.simplestoragemanager.logic.TerminalTitleLogic;
import net.interplay.simplestoragemanager.logic.UpgradeSlotRules;
import net.interplay.simplestoragemanager.network.TerminalClearCraftingPayload;
import net.interplay.simplestoragemanager.network.TerminalConnectionStatusPayload;
import net.interplay.simplestoragemanager.network.TerminalFilterSavePayload;
import net.interplay.simplestoragemanager.network.TerminalLockTogglePayload;
import net.interplay.simplestoragemanager.network.TerminalNoticeDismissPayload;
import net.interplay.simplestoragemanager.network.TerminalOrganizePayload;
import net.interplay.simplestoragemanager.network.TerminalRenamePayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewPayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewRequestPayload;
import net.interplay.simplestoragemanager.network.TerminalStorageClickPayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;
import net.interplay.simplestoragemanager.network.TerminalViewRequestPayload;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;
import org.joml.Vector2i;
import static net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen.*;

/** Responsibilities extracted from {@link StorageManagerGUIScreen} (Fabric 1.21.8). */
final class ScreenHover {
    private ScreenHover() { }

    static RemoteHit remoteHitAt(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        TerminalScreenLayout.Rect area = screen.variant.contentArea();
        if (!screen.isInside(area, mouseX, mouseY)) {
        return null;
        } else {
        double x = mouseX - (double)screen.left();
        double y = mouseY - (double)screen.top();
        int cursor = area.top() + 2 - screen.view.scrollOffset();

        for(ClientLayoutEntry entry : screen.layoutEntries()) {
        if (entry.notice() != null) {
        cursor += screen.sectionHeight(entry.notice().slotCount());
        } else {
        TerminalViewPayload.Section section = entry.section();
        int slotY = cursor + 12;

        for(int slot = 0; slot < section.slotCount(); ++slot) {
        int slotX = area.left() + slot % TerminalScreenLayout.MAIN_COLUMNS * TerminalScreenLayout.SLOT_SIZE;
        int currentY = slotY + slot / TerminalScreenLayout.MAIN_COLUMNS * TerminalScreenLayout.SLOT_SIZE;
        if (x >= (double)slotX && x < (double)(slotX + TerminalScreenLayout.SLOT_SIZE) && y >= (double)currentY && y < (double)(currentY + TerminalScreenLayout.SLOT_SIZE)) {
        return new RemoteHit(entry.sectionIndex(), slot, screen.visualRemotePreviewItems.getOrDefault(screen.key(entry.sectionIndex(), slot), screen.remoteItems.getOrDefault(screen.key(entry.sectionIndex(), slot), ItemStack.EMPTY)));
        }
        }

        cursor += screen.sectionHeight(section.slotCount());
        }
        }

        return null;
        }

    }

    static boolean clickNotice(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        int cursor = screen.variant.contentArea().top() + 2 - screen.view.scrollOffset();

        for(ClientLayoutEntry entry : screen.layoutEntries()) {
        if (entry.notice() != null) {
        int bottom = cursor + screen.sectionHeight(entry.notice().slotCount()) - 4;
        int crossX = screen.variant.contentArea().right() - 9;
        int crossY = cursor + 2;
        if (mouseX >= (double)(screen.left() + crossX) && mouseX < (double)(screen.left() + crossX + 7) && mouseY >= (double)(screen.top() + crossY) && mouseY < (double)(screen.top() + crossY + 7)) {
        TerminalViewPayload.Notice notice = entry.notice();
        ClientPlayNetworking.send(new TerminalNoticeDismissPayload(notice.dimension(), notice.pos()));
        return true;
        }

        cursor = bottom + 4;
        } else {
        cursor += screen.sectionHeight(entry.section().slotCount());
        }
        }

        return false;

    }

    static Slot staticSlotAt(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        double x = mouseX - (double)screen.left();
        double y = mouseY - (double)screen.top();
        if (screen.pointHit(screen.variant.result(), x, y)) {
        return screen.menu().slots.get(screen.menu().craftingResultIndex);
        } else {
        for(int row = 0; row < 3; ++row) {
        for(int column = 0; column < 3; ++column) {
        TerminalScreenLayout.Point point = new TerminalScreenLayout.Point(screen.variant.craftOrigin().x() + column * TerminalScreenLayout.SLOT_SIZE, screen.variant.craftOrigin().y() + row * TerminalScreenLayout.SLOT_SIZE);
        if (screen.pointHit(point, x, y)) {
        return screen.menu().slots.get(screen.menu().craftingGridStart + row * 3 + column);
        }
        }
        }

        for(int i = 0; i < 4; ++i) {
        if (screen.pointHit(screen.variant.armor()[i], x, y)) {
        return screen.menu().slots.get(screen.menu().armorStart + i);
        }
        }

        if (screen.pointHit(screen.variant.offhand(), x, y)) {
        return screen.menu().slots.get(screen.menu().offhandIndex);
        } else if (screen.pointHit(screen.variant.upgrade3(), x, y)) {
        return screen.menu().slots.get(screen.menu().upgradeStart);
        } else if (screen.pointHit(screen.variant.upgrade2(), x, y)) {
        return screen.menu().slots.get(screen.menu().upgradeStart + 1);
        } else if (screen.pointHit(screen.variant.upgrade1(), x, y)) {
        return screen.menu().slots.get(screen.menu().upgradeStart + 2);
        } else {
        for(int row = 0; row < 3; ++row) {
        for(int column = 0; column < TerminalScreenLayout.MAIN_COLUMNS; ++column) {
        TerminalScreenLayout.Point point = new TerminalScreenLayout.Point(screen.variant.inventoryOrigin().x() + column * TerminalScreenLayout.SLOT_SIZE, screen.variant.inventoryOrigin().y() + row * TerminalScreenLayout.SLOT_SIZE);
        if (screen.pointHit(point, x, y)) {
        return screen.menu().slots.get(screen.menu().mainInventoryStart + row * TerminalScreenLayout.MAIN_COLUMNS + column);
        }
        }
        }

        for(int column = 0; column < TerminalScreenLayout.MAIN_COLUMNS; ++column) {
        TerminalScreenLayout.Point point = new TerminalScreenLayout.Point(screen.variant.hotbarOrigin().x() + column * TerminalScreenLayout.SLOT_SIZE, screen.variant.hotbarOrigin().y());
        if (screen.pointHit(point, x, y)) {
        return screen.menu().slots.get(screen.menu().hotbarStart + column);
        }
        }

        return null;
        }
        }

    }

    static Slot getSlotAtRelative(StorageManagerGUIScreen screen, double x, double y) {
        TerminalScreenLayout.Point craftOrigin = screen.variant.craftOrigin();
        if (x >= (double)craftOrigin.x() && x < (double)(craftOrigin.x() + 54) && y >= (double)craftOrigin.y() && y < (double)(craftOrigin.y() + 54)) {
        int column = (int)((x - (double)craftOrigin.x()) / (double)TerminalScreenLayout.SLOT_SIZE);
        int row = (int)((y - (double)craftOrigin.y()) / (double)TerminalScreenLayout.SLOT_SIZE);
        if (column >= 0 && column < 3 && row >= 0 && row < 3) {
        return screen.menu().slots.get(screen.menu().craftingGridStart + row * 3 + column);
        }
        }

        TerminalScreenLayout.Point invOrigin = screen.variant.inventoryOrigin();
        if (x >= (double)invOrigin.x() && x < (double)(invOrigin.x() + 162) && y >= (double)invOrigin.y() && y < (double)(invOrigin.y() + 54)) {
        int column = (int)((x - (double)invOrigin.x()) / (double)TerminalScreenLayout.SLOT_SIZE);
        int row = (int)((y - (double)invOrigin.y()) / (double)TerminalScreenLayout.SLOT_SIZE);
        if (column >= 0 && column < 9 && row >= 0 && row < 3) {
        return screen.menu().slots.get(screen.menu().mainInventoryStart + row * TerminalScreenLayout.MAIN_COLUMNS + column);
        }
        }

        TerminalScreenLayout.Point hotbarOrigin = screen.variant.hotbarOrigin();
        if (x >= (double)hotbarOrigin.x() && x < (double)(hotbarOrigin.x() + TerminalScreenLayout.MAIN_COLUMNS * TerminalScreenLayout.SLOT_SIZE) && y >= (double)hotbarOrigin.y() && y < (double)(hotbarOrigin.y() + TerminalScreenLayout.SLOT_SIZE)) {
        int column = (int)((x - (double)hotbarOrigin.x()) / (double)TerminalScreenLayout.SLOT_SIZE);
        if (column >= 0 && column < 9) {
        return screen.menu().slots.get(screen.menu().hotbarStart + column);
        }
        }

        return null;

    }

    /**
     * Retângulo absoluto (16x16) do slot sob o mouse, na mesma ordem de prioridade de
     * {@link StorageManagerGUIScreen#getHoveredItem}: inventários remotos, grade/inventário/
     * hotbar e resultado do craft. Usado pela integração com o JEI para expor a área do item
     * sob o cursor; retorna {@code null} quando não há item sob o mouse.
     */
    static Rect2i getHoveredSlotRect(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        TerminalScreenLayout.Rect area = screen.variant.contentArea();
        if (screen.isInside(area, mouseX, mouseY)) {
            double x = mouseX - (double) screen.left();
            double y = mouseY - (double) screen.top();
            int cursor = area.top() + 2 - screen.view.scrollOffset();
            for (ClientLayoutEntry entry : screen.layoutEntries()) {
                if (entry.notice() != null) {
                    cursor += screen.sectionHeight(entry.notice().slotCount());
                    continue;
                }
                TerminalViewPayload.Section section = entry.section();
                int slotY = cursor + 12;
                for (int slot = 0; slot < section.slotCount(); ++slot) {
                    int slotX = area.left() + slot % TerminalScreenLayout.MAIN_COLUMNS * TerminalScreenLayout.SLOT_SIZE;
                    int currentY = slotY + slot / TerminalScreenLayout.MAIN_COLUMNS * TerminalScreenLayout.SLOT_SIZE;
                    if (x >= (double) slotX && x < (double) (slotX + TerminalScreenLayout.SLOT_SIZE)
                            && y >= (double) currentY && y < (double) (currentY + TerminalScreenLayout.SLOT_SIZE)) {
                        ItemStack stack = screen.visualRemotePreviewItems.getOrDefault(
                                screen.key(entry.sectionIndex(), slot),
                                screen.remoteItems.getOrDefault(screen.key(entry.sectionIndex(), slot), ItemStack.EMPTY));
                        if (!stack.isEmpty()) {
                            return new Rect2i(screen.left() + slotX + 1, screen.top() + currentY + 1, 16, 16);
                        }
                    }
                }
                cursor += screen.sectionHeight(section.slotCount());
            }
        }

        double x = mouseX - (double) screen.left();
        double y = mouseY - (double) screen.top();
        TerminalScreenLayout.Point[] origins = {
            screen.variant.craftOrigin(), screen.variant.inventoryOrigin(), screen.variant.hotbarOrigin()
        };
        int[] rows = {3, 3, 1};
        int[] columns = {3, TerminalScreenLayout.MAIN_COLUMNS, TerminalScreenLayout.MAIN_COLUMNS};
        for (int group = 0; group < origins.length; ++group) {
            TerminalScreenLayout.Point origin = origins[group];
            if (x >= (double) origin.x() && x < (double) (origin.x() + columns[group] * TerminalScreenLayout.SLOT_SIZE)
                    && y >= (double) origin.y() && y < (double) (origin.y() + rows[group] * TerminalScreenLayout.SLOT_SIZE)) {
                int column = (int) ((x - (double) origin.x()) / (double) TerminalScreenLayout.SLOT_SIZE);
                int row = (int) ((y - (double) origin.y()) / (double) TerminalScreenLayout.SLOT_SIZE);
                Slot slot = ScreenHover.getSlotAtRelative(screen, x, y);
                if (slot != null && !slot.getItem().isEmpty()) {
                    return new Rect2i(screen.left() + origin.x() + column * TerminalScreenLayout.SLOT_SIZE + 1,
                            screen.top() + origin.y() + row * TerminalScreenLayout.SLOT_SIZE + 1, 16, 16);
                }
            }
        }

        if (screen.pointHit(screen.variant.result(), x, y)) {
            ItemStack result = screen.menu().slots.get(screen.menu().craftingResultIndex).getItem();
            if (!result.isEmpty()) {
                return new Rect2i(screen.left() + screen.variant.result().x() + 1,
                        screen.top() + screen.variant.result().y() + 1, 16, 16);
            }
        }

        return null;
    }

    static List<ClientLayoutEntry> layoutEntries(StorageManagerGUIScreen screen) {
        if (screen.cachedLayoutEntries != null && screen.cachedLayoutRevision == screen.layoutRevision) {
        return screen.cachedLayoutEntries;
        } else {
        List<TerminalViewPayload.Notice> notices = new ArrayList<>(screen.view.notices());
        notices.sort(Comparator.comparingInt(TerminalViewPayload.Notice::sectionIndex));
        List<ClientLayoutEntry> entries = new ArrayList<>();
        int noticeIndex = 0;

        for(int sectionIndex = 0; sectionIndex < screen.view.sections().size(); ++sectionIndex) {
        while(noticeIndex < notices.size() && (notices.get(noticeIndex)).sectionIndex() <= sectionIndex) {
        entries.add(StorageManagerGUIScreen.ClientLayoutEntry.notice(notices.get(noticeIndex++)));
        }

        entries.add(StorageManagerGUIScreen.ClientLayoutEntry.section(sectionIndex, screen.view.sections().get(sectionIndex)));
        }

        while(noticeIndex < notices.size()) {
        entries.add(StorageManagerGUIScreen.ClientLayoutEntry.notice(notices.get(noticeIndex++)));
        }

        screen.cachedLayoutEntries = entries;
        screen.cachedLayoutRevision = screen.layoutRevision;
        return entries;
        }

    }

}
