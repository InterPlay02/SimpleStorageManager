package net.interplay.simplestoragemanager.client.gui;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.InputConstants;
import org.joml.Vector2i;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.network.TerminalNoticeDismissPayload;
import net.interplay.simplestoragemanager.network.TerminalClearCraftingPayload;
import net.interplay.simplestoragemanager.network.TerminalStorageClickPayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewPayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewRequestPayload;
import net.interplay.simplestoragemanager.network.TerminalConnectionStatusPayload;
import net.interplay.simplestoragemanager.network.TerminalLockTogglePayload;
import net.interplay.simplestoragemanager.network.TerminalOrganizePayload;
import net.interplay.simplestoragemanager.network.TerminalRenamePayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;
import net.interplay.simplestoragemanager.network.TerminalViewRequestPayload;
import net.interplay.simplestoragemanager.config.SimplestoragemanagerConfig;
import net.interplay.simplestoragemanager.logic.InventoryFilterLogic;
import net.interplay.simplestoragemanager.logic.TerminalScaleChoice;
import net.interplay.simplestoragemanager.logic.TerminalInsertionRules;
import net.interplay.simplestoragemanager.logic.TerminalTitleLogic;
import net.interplay.simplestoragemanager.logic.UpgradeSlotRules;
import net.interplay.simplestoragemanager.logic.ManualInsertionRules;
import net.interplay.simplestoragemanager.network.TerminalFilterSavePayload;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModScreens;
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
import java.util.Set;
import java.util.UUID;
import static net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen.*;

/** Responsibilities extracted from {@link StorageManagerGUIScreen} (NeoForge 1.21.11 port). */
final class ScreenHover {
    private ScreenHover() { }

    static RemoteHit remoteHitAt(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        final Long2ObjectOpenHashMap<ItemStack> remoteItems = screen.remoteItems;
        TerminalScreenLayout.Variant variant = screen.variant;
        final Long2ObjectOpenHashMap<ItemStack> visualRemotePreviewItems = screen.visualRemotePreviewItems;
        int leftPos = screen.left();
        int topPos = screen.top();
TerminalScreenLayout.Rect area = variant.contentArea();
        if (!screen.isInside(area, mouseX, mouseY)) return null;
        double x = mouseX - leftPos;
        double y = mouseY - topPos;
        int cursor = area.top() + 2 - screen.view.scrollOffset();
        for (ClientLayoutEntry entry : layoutEntries(screen)) {
            if (entry.notice() != null) {
                cursor += screen.sectionHeight(entry.notice().slotCount());
                continue;
            }
            TerminalViewPayload.Section section = entry.section();
            int slotY = cursor + 12;
            for (int slot = 0; slot < section.slotCount(); slot++) {
                int slotX = area.left() + (slot % 9) * SLOT_SIZE;
                int currentY = slotY + (slot / 9) * SLOT_SIZE;
                if (x >= slotX && x < slotX + SLOT_SIZE && y >= currentY && y < currentY + SLOT_SIZE) {
                    return new RemoteHit(entry.sectionIndex(), slot,
                            visualRemotePreviewItems.getOrDefault(screen.key(entry.sectionIndex(), slot),
                                    remoteItems.getOrDefault(screen.key(entry.sectionIndex(), slot), ItemStack.EMPTY)));
                }
            }
            cursor += screen.sectionHeight(section.slotCount());
        }
        return null;
    }

    static boolean clickNotice(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        TerminalScreenLayout.Variant variant = screen.variant;
        int leftPos = screen.left();
        int topPos = screen.top();
int cursor = variant.contentArea().top() + 2 - screen.view.scrollOffset();
        for (ClientLayoutEntry entry : layoutEntries(screen)) {
            if (entry.notice() != null) {
                int bottom = cursor + screen.sectionHeight(entry.notice().slotCount()) - 4;
                int crossX = variant.contentArea().right() - 9;
                int crossY = cursor + 2;
                if (mouseX >= leftPos + crossX && mouseX < leftPos + crossX + 7
                        && mouseY >= topPos + crossY && mouseY < topPos + crossY + 7) {
                    TerminalViewPayload.Notice notice = entry.notice();
                ClientPacketDistributor.sendToServer(new TerminalNoticeDismissPayload(notice.dimension(), notice.pos()));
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
        TerminalScreenLayout.Variant variant = screen.variant;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
        int leftPos = screen.left();
        int topPos = screen.top();
double x = mouseX - leftPos;
        double y = mouseY - topPos;
        if (screen.pointHit(variant.result(), x, y)) return menu.slots.get(menu.craftingResultIndex);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                TerminalScreenLayout.Point point = new TerminalScreenLayout.Point(
                        variant.craftOrigin().x() + column * SLOT_SIZE,
                        variant.craftOrigin().y() + row * SLOT_SIZE);
                if (screen.pointHit(point, x, y)) {
                    return menu.slots.get(menu.craftingGridStart + row * 3 + column);
                }
            }
        }
        for (int i = 0; i < 4; i++) if (screen.pointHit(variant.armor()[i], x, y)) return menu.slots.get(menu.armorStart + i);
        if (screen.pointHit(variant.offhand(), x, y)) return menu.slots.get(menu.offhandIndex);
        if (screen.pointHit(variant.upgrade3(), x, y)) return menu.slots.get(menu.upgradeStart);
        if (screen.pointHit(variant.upgrade2(), x, y)) return menu.slots.get(menu.upgradeStart + 1);
        if (screen.pointHit(variant.upgrade1(), x, y)) return menu.slots.get(menu.upgradeStart + 2);
        for (int row = 0; row < 3; row++) for (int column = 0; column < 9; column++) {
            TerminalScreenLayout.Point point = new TerminalScreenLayout.Point(variant.inventoryOrigin().x() + column * 18,
                    variant.inventoryOrigin().y() + row * 18);
            if (screen.pointHit(point, x, y)) return menu.slots.get(menu.mainInventoryStart + row * 9 + column);
        }
        for (int column = 0; column < 9; column++) {
            TerminalScreenLayout.Point point = new TerminalScreenLayout.Point(variant.hotbarOrigin().x() + column * 18,
                    variant.hotbarOrigin().y());
            if (screen.pointHit(point, x, y)) return menu.slots.get(menu.hotbarStart + column);
        }
        return null;
    }

    static Slot getSlotAtRelative(StorageManagerGUIScreen screen, double x, double y) {
        TerminalScreenLayout.Variant variant = screen.variant;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
// Crafting grid: 3x3
        TerminalScreenLayout.Point craftOrigin = variant.craftOrigin();
        if (x >= craftOrigin.x() && x < craftOrigin.x() + 54
                && y >= craftOrigin.y() && y < craftOrigin.y() + 54) {
            int column = (int) ((x - craftOrigin.x()) / 18);
            int row = (int) ((y - craftOrigin.y()) / 18);
            if (column >= 0 && column < 3 && row >= 0 && row < 3) {
                return menu.slots.get(menu.craftingGridStart + row * 3 + column);
            }
        }
        // Player main inventory: 3 rows x 9 columns
        TerminalScreenLayout.Point invOrigin = variant.inventoryOrigin();
        if (x >= invOrigin.x() && x < invOrigin.x() + 162
                && y >= invOrigin.y() && y < invOrigin.y() + 54) {
            int column = (int) ((x - invOrigin.x()) / 18);
            int row = (int) ((y - invOrigin.y()) / 18);
            if (column >= 0 && column < 9 && row >= 0 && row < 3) {
                return menu.slots.get(menu.mainInventoryStart + row * 9 + column);
            }
        }
        // Hotbar: 1 row x 9 columns
        TerminalScreenLayout.Point hotbarOrigin = variant.hotbarOrigin();
        if (x >= hotbarOrigin.x() && x < hotbarOrigin.x() + 162
                && y >= hotbarOrigin.y() && y < hotbarOrigin.y() + 18) {
            int column = (int) ((x - hotbarOrigin.x()) / 18);
            if (column >= 0 && column < 9) {
                return menu.slots.get(menu.hotbarStart + column);
            }
        }
        return null;
    }

    static Rect2i getHoveredSlotRect(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
return TerminalHoverHit.hovered(hoverContext(screen), mouseX, mouseY).slotRect();
    }

    static TerminalHoverHit.Context hoverContext(StorageManagerGUIScreen screen) {
        final Long2ObjectOpenHashMap<ItemStack> remoteItems = screen.remoteItems;
        TerminalScreenLayout.Variant variant = screen.variant;
        final Long2ObjectOpenHashMap<ItemStack> visualRemotePreviewItems = screen.visualRemotePreviewItems;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
        int leftPos = screen.left();
        int topPos = screen.top();
return new TerminalHoverHit.Context(variant, screen.view, visualRemotePreviewItems, remoteItems,
                menu, leftPos, topPos);
    }

    static List<ClientLayoutEntry> layoutEntries(StorageManagerGUIScreen screen) {
        int cachedLayoutRevision = screen.cachedLayoutRevision;
        int layoutRevision = screen.layoutRevision;
if (screen.cachedLayoutEntries != null && cachedLayoutRevision == layoutRevision) {
            return screen.cachedLayoutEntries;
        }
        List<TerminalViewPayload.Notice> notices = new ArrayList<>(screen.view.notices());
        notices.sort(Comparator.comparingInt(TerminalViewPayload.Notice::sectionIndex));
        List<ClientLayoutEntry> entries = new ArrayList<>();
        int noticeIndex = 0;
        for (int sectionIndex = 0; sectionIndex < screen.view.sections().size(); sectionIndex++) {
            while (noticeIndex < notices.size()
                    && notices.get(noticeIndex).sectionIndex() <= sectionIndex) {
                entries.add(ClientLayoutEntry.notice(notices.get(noticeIndex++)));
            }
            entries.add(ClientLayoutEntry.section(sectionIndex, screen.view.sections().get(sectionIndex)));
        }
        while (noticeIndex < notices.size()) {
            entries.add(ClientLayoutEntry.notice(notices.get(noticeIndex++)));
        }
        screen.cachedLayoutEntries = entries;
        screen.cachedLayoutRevision = layoutRevision;
        return entries;
    }

}
