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
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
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
final class ScreenTitleEditing {
    private ScreenTitleEditing() { }

    static int measureTitleWidth(StorageManagerGUIScreen screen, String text) {
        List<FormattedCharSequence> lines = screen.font().split(Component.literal(text), Integer.MAX_VALUE);
        return lines.isEmpty() ? 0 : screen.font().width(lines.get(0));

    }

    static double animatedTitleOffset(StorageManagerGUIScreen screen, int sectionIndex, int maxScroll) {
        if (maxScroll <= 0) {
        screen.titleScrollAnimations.remove(sectionIndex);
        return (double)0.0F;
        } else {
        TitleScrollAnimation animation = screen.titleScrollAnimations.computeIfAbsent(sectionIndex, (ignored) -> new TitleScrollAnimation());
        if (animation.startedAtTick < 0L) {
        animation.startedAtTick = screen.menu().world.getGameTime();
        }

        return TerminalTitleLogic.scrollOffset(screen.menu().world.getGameTime(), animation.startedAtTick, TerminalTitleLogic.directionTicks(), TerminalTitleLogic.pauseTicks(), (double)maxScroll);
        }

    }

    static void drawClippedTitle(StorageManagerGUIScreen screen, GuiGraphics graphics, Component label, int titleX, int titleY, double offset) {
        int boxTop = titleY - 1;
        graphics.enableScissor(titleX, boxTop, titleX + TerminalScreenLayout.TITLE_BOX_WIDTH, boxTop + screen.titleBoxHeight);

        try {
        graphics.drawString(screen.font(), label, titleX + (int)Math.round(offset), titleY, MENU_TITLE_COLOR, false);
        } finally {
        graphics.disableScissor();
        }

    }

    static void updateTitleEditBoxRect(StorageManagerGUIScreen screen, int sectionIndex) {
        if (!screen.view.sections().isEmpty()) {
        if (sectionIndex >= 0 && sectionIndex < screen.view.sections().size()) {
        TerminalScreenLayout.Rect area = screen.variant.contentArea();
        int cursor = area.top() + 2 - screen.view.scrollOffset();

        for(ClientLayoutEntry entry : screen.layoutEntries()) {
        if (entry.notice() != null) {
        cursor += screen.sectionHeight(entry.notice().slotCount());
        } else {
        if (entry.sectionIndex() == sectionIndex) {
        screen.titleEditBox.setX(screen.left() + area.left() + 4);
        screen.titleEditBox.setY(screen.top() + cursor + 2);
        screen.titleEditBox.setWidth(TerminalScreenLayout.TITLE_BOX_WIDTH);
        screen.titleEditBox.setHeight(screen.titleBoxHeight);
        return;
        }

        TerminalViewPayload.Section section = entry.section();
        int slotY = cursor + 12;
        int bottom = slotY + Math.max(1, (section.slotCount() + TerminalScreenLayout.MAIN_COLUMNS - 1) / TerminalScreenLayout.MAIN_COLUMNS) * TerminalScreenLayout.SLOT_SIZE + 2;
        cursor = bottom + 4;
        }
        }

        }
        }

    }

    static void startTitleEdit(StorageManagerGUIScreen screen, int sectionIndex) {
        if (!screen.view.sections().isEmpty()) {
        if (sectionIndex >= 0 && sectionIndex < screen.view.sections().size()) {
        screen.editingSection = sectionIndex;
        screen.editingBackupName = (screen.view.sections().get(sectionIndex)).label().getString();
        if (screen.titleEditBox != null) {
        screen.titleEditBox.setValue(screen.editingBackupName);
        screen.titleEditBox.setCursorPosition(screen.editingBackupName.length());
        screen.lastTitleClickSection = -1;
        screen.titleEditBox.setVisible(true);
        screen.setFocused(screen.titleEditBox);
        }
        }
        }

    }

    static void confirmTitleEdit(StorageManagerGUIScreen screen) {
        if (screen.editingSection >= 0) {
        int sectionIndex = screen.editingSection;
        String newName = screen.titleEditBox == null ? screen.editingBackupName : screen.titleEditBox.getValue();
        if (newName == null) {
        newName = "";
        }

        screen.editingSection = -1;
        if (screen.titleEditBox != null) {
        screen.titleEditBox.setValue("");
        screen.titleEditBox.setVisible(false);
        }

        screen.setFocused(null);
        screen.setSectionLabel(sectionIndex, Component.literal(newName));
        ClientPlayNetworking.send(new TerminalRenamePayload(sectionIndex, newName));
        }

    }

    static void cancelTitleEdit(StorageManagerGUIScreen screen) {
        if (screen.editingSection >= 0) {
        int sectionIndex = screen.editingSection;
        screen.editingSection = -1;
        if (screen.titleEditBox != null) {
        screen.titleEditBox.setValue("");
        screen.titleEditBox.setVisible(false);
        }

        screen.setFocused(null);
        screen.setSectionLabel(sectionIndex, Component.literal(screen.editingBackupName));
        }

    }

    static int titleSectionAt(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        TerminalScreenLayout.Rect area = screen.variant.contentArea();
        if (!screen.isInside(area, mouseX, mouseY)) {
        return -1;
        } else {
        int cursor = area.top() + 2 - screen.view.scrollOffset();

        for(ClientLayoutEntry entry : screen.layoutEntries()) {
        if (entry.notice() != null) {
        cursor += screen.sectionHeight(entry.notice().slotCount());
        } else {
        TerminalViewPayload.Section section = entry.section();
        int slotY = cursor + 12;
        int bottom = slotY + Math.max(1, (section.slotCount() + TerminalScreenLayout.MAIN_COLUMNS - 1) / TerminalScreenLayout.MAIN_COLUMNS) * TerminalScreenLayout.SLOT_SIZE + 2;
        int titleX = screen.left() + area.left() + 4;
        int titleY = screen.top() + cursor + 2;
        if (titleY + screen.titleBoxHeight > screen.top() + area.top() && titleY < screen.top() + area.bottom()) {
        if (mouseX >= (double)titleX && mouseX < (double)(titleX + TerminalScreenLayout.TITLE_BOX_WIDTH) && mouseY >= (double)titleY && mouseY < (double)(titleY + screen.titleBoxHeight)) {
        return entry.sectionIndex();
        }

        cursor = bottom + 4;
        } else {
        cursor = bottom + 4;
        }
        }
        }

        return -1;
        }

    }

    static void handleTitleClick(StorageManagerGUIScreen screen, int sectionIndex, double mouseX, double mouseY, int button) {
        if (button == 0) {
        if (!screen.isFilterEditing(sectionIndex)) {
        long now = System.currentTimeMillis();
        boolean doubleClick = sectionIndex == screen.lastTitleClickSection && now - screen.lastTitleClickTime < 500L && Math.abs(mouseX - screen.lastTitleClickX) < (double)3.0F && Math.abs(mouseY - screen.lastTitleClickY) < (double)3.0F;
        screen.lastTitleClickSection = sectionIndex;
        screen.lastTitleClickTime = now;
        screen.lastTitleClickX = mouseX;
        screen.lastTitleClickY = mouseY;
        if (doubleClick) {
        screen.startTitleEdit(sectionIndex);
        }

        }
        }

    }

}
