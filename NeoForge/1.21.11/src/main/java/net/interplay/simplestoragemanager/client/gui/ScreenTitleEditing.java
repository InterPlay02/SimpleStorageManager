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
final class ScreenTitleEditing {
    private ScreenTitleEditing() { }

    static int measureTitleWidth(StorageManagerGUIScreen screen, String text) {
        net.minecraft.client.gui.Font font = screen.font();
        net.minecraft.client.Minecraft minecraft = screen.mc();
List<net.minecraft.util.FormattedCharSequence> lines = font.split(Component.literal(text), Integer.MAX_VALUE);
        if (lines.isEmpty()) return 0;
        return font.width(lines.get(0));
    }

    static double animatedTitleOffset(StorageManagerGUIScreen screen, int sectionIndex, int maxScroll) {
        final Map<Integer, TitleScrollAnimation> titleScrollAnimations = screen.titleScrollAnimations;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
if (maxScroll <= 0) {
            titleScrollAnimations.remove(sectionIndex);
            return 0.0;
        }
        TitleScrollAnimation animation = titleScrollAnimations.computeIfAbsent(sectionIndex,
                ignored -> new TitleScrollAnimation());
        if (animation.startedAtTick < 0L) {
            animation.startedAtTick = screen.menu().world.getGameTime();
        }
        return TerminalTitleLogic.scrollOffset(screen.menu().world.getGameTime(), animation.startedAtTick,
                TerminalTitleLogic.directionTicks(), TerminalTitleLogic.pauseTicks(), maxScroll);
    }

    static void drawClippedTitle(StorageManagerGUIScreen screen, GuiGraphics graphics, Component label, int titleX, int titleY, double offset) {
        int titleBoxHeight = screen.titleBoxHeight;
        net.minecraft.client.gui.Font font = screen.font();
int boxTop = titleY - 1;
        graphics.enableScissor(titleX, boxTop, titleX + TerminalScreenLayout.TITLE_BOX_WIDTH,
                boxTop + titleBoxHeight);
        try {
            graphics.drawString(font, label, titleX + (int) Math.round(offset), titleY, 0xFFFFFFFF, false);
        } finally {
            graphics.disableScissor();
        }
    }

    static void updateTitleEditBoxRect(StorageManagerGUIScreen screen, int sectionIndex) {
        int titleBoxHeight = screen.titleBoxHeight;
        EditBox titleEditBox = screen.titleEditBox;
        TerminalScreenLayout.Variant variant = screen.variant;
        int leftPos = screen.left();
        int topPos = screen.top();
if (screen.view.sections().isEmpty()) return;
        if (sectionIndex < 0 || sectionIndex >= screen.view.sections().size()) return;
        TerminalScreenLayout.Rect area = variant.contentArea();
        int cursor = area.top() + 2 - screen.view.scrollOffset();
        for (ClientLayoutEntry entry : ScreenHover.layoutEntries(screen)) {
            if (entry.notice() != null) {
                cursor += screen.sectionHeight(entry.notice().slotCount());
                continue;
            }
            if (entry.sectionIndex() == sectionIndex) {
                titleEditBox.setX(leftPos + area.left() + 4);
                titleEditBox.setY(topPos + cursor + 2);
                titleEditBox.setWidth(TerminalScreenLayout.TITLE_BOX_WIDTH);
                titleEditBox.setHeight(titleBoxHeight);
                return;
            }
            TerminalViewPayload.Section section = entry.section();
            int slotY = cursor + 12;
            int bottom = slotY + Math.max(1, (section.slotCount() + 8) / 9) * SLOT_SIZE + 2;
            cursor = bottom + 4;
        }
    }

    static void startTitleEdit(StorageManagerGUIScreen screen, int sectionIndex) {
        String editingBackupName = screen.editingBackupName;
        int editingSection = screen.editingSection;
        int lastTitleClickSection = screen.lastTitleClickSection;
        EditBox titleEditBox = screen.titleEditBox;
if (screen.view.sections().isEmpty()) return;
        if (sectionIndex < 0 || sectionIndex >= screen.view.sections().size()) return;
        screen.editingSection = sectionIndex;
        screen.editingBackupName = screen.view.sections().get(sectionIndex).label().getString();
        if (titleEditBox == null) return;
        titleEditBox.setValue(screen.editingBackupName);
        titleEditBox.setCursorPosition(screen.editingBackupName.length());
        screen.lastTitleClickSection = -1;
        titleEditBox.setVisible(true);
        screen.setFocused(titleEditBox);
    }

    static void confirmTitleEdit(StorageManagerGUIScreen screen) {
        String editingBackupName = screen.editingBackupName;
        int editingSection = screen.editingSection;
        EditBox titleEditBox = screen.titleEditBox;
if (editingSection < 0) return;
        int sectionIndex = editingSection;
        String newName = titleEditBox == null ? editingBackupName : titleEditBox.getValue();
        if (newName == null) newName = "";
        screen.editingSection = -1;
        if (titleEditBox != null) {
            titleEditBox.setValue("");
            titleEditBox.setVisible(false);
        }
        screen.setFocused(null);
        ScreenViewState.setSectionLabel(screen, sectionIndex, Component.literal(newName));
        ClientPacketDistributor.sendToServer(new TerminalRenamePayload(sectionIndex, newName));
    }

    static void cancelTitleEdit(StorageManagerGUIScreen screen) {
        String editingBackupName = screen.editingBackupName;
        int editingSection = screen.editingSection;
        EditBox titleEditBox = screen.titleEditBox;
if (editingSection < 0) return;
        int sectionIndex = editingSection;
        screen.editingSection = -1;
        if (titleEditBox != null) {
            titleEditBox.setValue("");
            titleEditBox.setVisible(false);
        }
        screen.setFocused(null);
        ScreenViewState.setSectionLabel(screen, sectionIndex, Component.literal(editingBackupName));
    }

    static int titleSectionAt(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        int titleBoxHeight = screen.titleBoxHeight;
        TerminalScreenLayout.Variant variant = screen.variant;
        int leftPos = screen.left();
        int topPos = screen.top();
TerminalScreenLayout.Rect area = variant.contentArea();
        // Somente cliques dentro da Ã¡rea de conteÃºdo podem atingir caixas de tÃ­tulo.
        // Impede que tÃ­tulos escondidos fora do viewport bloqueiem cliques no resto da GUI
        // (ex.: inventÃ¡rio principal do player logo abaixo).
        if (!screen.isInside(area, mouseX, mouseY)) return -1;
        int cursor = area.top() + 2 - screen.view.scrollOffset();
        for (ClientLayoutEntry entry : ScreenHover.layoutEntries(screen)) {
            if (entry.notice() != null) {
                cursor += screen.sectionHeight(entry.notice().slotCount());
                continue;
            }
            TerminalViewPayload.Section section = entry.section();
            int top = cursor;
            int slotY = top + 12;
            int bottom = slotY + Math.max(1, (section.slotCount() + 8) / 9) * SLOT_SIZE + 2;
            int titleX = leftPos + area.left() + 4;
            int titleY = topPos + top + 2;
            // Ignore seÃ§Ãµes cujo tÃ­tulo estÃ¡ completamente fora da Ã¡rea visÃ­vel
            // (acima ou abaixo do viewport por causa do rolagem).
            if (titleY + titleBoxHeight <= topPos + area.top()
                    || titleY >= topPos + area.bottom()) {
                cursor = bottom + 4;
                continue;
            }
            if (mouseX >= titleX && mouseX < titleX + TerminalScreenLayout.TITLE_BOX_WIDTH
                    && mouseY >= titleY && mouseY < titleY + titleBoxHeight) {
                return entry.sectionIndex();
            }
            cursor = bottom + 4;
        }
        return -1;
    }

    static void handleTitleClick(StorageManagerGUIScreen screen, int sectionIndex, double mouseX, double mouseY, int button) {
        int lastTitleClickSection = screen.lastTitleClickSection;
        long lastTitleClickTime = screen.lastTitleClickTime;
        double lastTitleClickX = screen.lastTitleClickX;
        double lastTitleClickY = screen.lastTitleClickY;
if (button != 0) return;
        if (ScreenSectionMenus.isFilterEditing(screen, sectionIndex)) return;
        long now = System.currentTimeMillis();
        boolean doubleClick = sectionIndex == lastTitleClickSection
                && now - lastTitleClickTime < 500L
                && Math.abs(mouseX - lastTitleClickX) < 3.0
                && Math.abs(mouseY - lastTitleClickY) < 3.0;
        screen.lastTitleClickSection = sectionIndex;
        screen.lastTitleClickTime = now;
        screen.lastTitleClickX = mouseX;
        screen.lastTitleClickY = mouseY;
        if (doubleClick) startTitleEdit(screen, sectionIndex);
    }

}

