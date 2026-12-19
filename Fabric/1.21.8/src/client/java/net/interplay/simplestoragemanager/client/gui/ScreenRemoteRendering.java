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
final class ScreenRemoteRendering {
    private ScreenRemoteRendering() { }

    static void renderBg(StorageManagerGUIScreen screen, GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, screen.variant == TerminalScreenLayout.BIG ? BIG_TEXTURE : SMALL_TEXTURE, screen.left(), screen.top(), 0.0F, 0.0F, screen.imageW(), screen.imageH(), screen.imageW(), screen.imageH());
        screen.renderPlayer(graphics, mouseX, mouseY);
        TerminalScreenLayout.Rect area = screen.variant.contentArea();
        int clipLeft = screen.left() + area.left();
        int clipTop = screen.top() + area.top();
        int clipRight = screen.left() + area.right() + 1;
        int clipBottom = screen.top() + area.bottom() + 1;
        graphics.enableScissor(clipLeft, clipTop, clipRight, clipBottom);
        screen.drawRemoteSections(graphics, mouseX, mouseY);
        graphics.disableScissor();
        boolean enabled = screen.view.maxScroll() > 0 && !screen.view.sections().isEmpty();
        ResourceLocation scroller = enabled ? SCROLLER_TEXTURE : SCROLLER_DISABLED_TEXTURE;
        int travel = screen.variant.scrollTrack().height() - 15;
        int scrollerY = screen.variant.scrollTrack().top();
        if (enabled && screen.view.maxScroll() > 0) {
        scrollerY += (int)((double)screen.view.scrollOffset() / (double)screen.view.maxScroll() * (double)travel);
        }

        graphics.blit(RenderPipelines.GUI_TEXTURED, scroller, screen.left() + screen.variant.scrollTrack().left(), screen.top() + scrollerY, 0.0F, 0.0F, 12, 15, 12, 15);
        screen.renderStaticItems(graphics);
        screen.renderCrafting(graphics);
        ResourceLocation cross = screen.isPointInside(screen.variant.cross(), TerminalScreenLayout.BUTTON_SIZE, (double)mouseX, (double)mouseY) ? CROSS_HIGHLIGHTED_TEXTURE : CROSS_TEXTURE;
        graphics.blit(RenderPipelines.GUI_TEXTURED, cross, screen.left() + screen.variant.cross().x(), screen.top() + screen.variant.cross().y(), 0.0F, 0.0F, TerminalScreenLayout.BUTTON_SIZE, TerminalScreenLayout.BUTTON_SIZE, TerminalScreenLayout.BUTTON_SIZE, TerminalScreenLayout.BUTTON_SIZE);
        boolean lockHovered = screen.isPointInside(screen.variant.lockButton(), TerminalScreenLayout.LOCK_BUTTON_SIZE, (double)mouseX, (double)mouseY);
        ResourceLocation lockTexture = screen.view.locked() ? (lockHovered ? LOCKED_HIGHLIGHTED_TEXTURE : LOCKED_TEXTURE) : (lockHovered ? UNLOCKED_HIGHLIGHTED_TEXTURE : UNLOCKED_TEXTURE);
        graphics.blit(RenderPipelines.GUI_TEXTURED, lockTexture, screen.left() + screen.variant.lockButton().x(), screen.top() + screen.variant.lockButton().y(), 0.0F, 0.0F, TerminalScreenLayout.LOCK_BUTTON_SIZE, TerminalScreenLayout.LOCK_BUTTON_SIZE, TerminalScreenLayout.LOCK_BUTTON_SIZE, TerminalScreenLayout.LOCK_BUTTON_SIZE);

    }

    static void renderPlayer(StorageManagerGUIScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, screen.left() + screen.variant.playerPortrait().left(), screen.top() + screen.variant.playerPortrait().top(), screen.left() + screen.variant.playerPortrait().right(), screen.top() + screen.variant.playerPortrait().bottom(), 30, 0.0625F, (float)mouseX, (float)mouseY, screen.player);

    }

    static void drawRemoteSections(StorageManagerGUIScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        TerminalScreenLayout.Rect area = screen.variant.contentArea();
        int cursor = area.top() + 2 - screen.view.scrollOffset();
        int viewportTop = area.top();
        int viewportBottom = area.bottom();
        screen.hoveredRemote = null;
        screen.hoveredUnavailableIcon = false;
        screen.hoveredNoticeDismiss = false;
        screen.hoveredOrganizeSection = -1;
        screen.hoveredFilterSection = -1;

        for(ClientLayoutEntry entry : screen.layoutEntries()) {
        if (entry.notice() != null) {
        int bottom = cursor + screen.sectionHeight(entry.notice().slotCount()) - 4;
        if (bottom > viewportTop && cursor < viewportBottom) {
        screen.drawReplacementNotice(graphics, entry.notice(), area.left(), cursor, area.right(), bottom, mouseX, mouseY);
        }

        cursor = bottom + 4;
        } else {
        int index = entry.sectionIndex();
        TerminalViewPayload.Section section = entry.section();
        int rows = Math.max(1, (section.slotCount() + TerminalScreenLayout.MAIN_COLUMNS - 1) / TerminalScreenLayout.MAIN_COLUMNS);
        int slotY = cursor + 12;
        int bottom = slotY + rows * TerminalScreenLayout.SLOT_SIZE + 2;
        if (bottom > viewportTop && cursor < viewportBottom) {
        boolean unavailable = section.connectionStatus() != ConnectionStatus.AVAILABLE;
        screen.drawDottedFrame(graphics, area.left(), cursor, area.right(), bottom, unavailable ? -25787 : -3092272);
        boolean filterEditing = screen.isFilterEditing(index);
        if (filterEditing) {
        screen.drawClippedTitle(graphics, Component.translatable("gui.simplestoragemanager.storage_manager_gui.filter_editor_title"), screen.left() + area.left() + 4, screen.top() + cursor + 2, (double)0.0F);
        } else if (screen.editingSection == index) {
        screen.updateTitleEditBoxRect(index);
        } else {
        String titleText = section.label().getString();
        int textWidth = screen.measureTitleWidth(titleText);
        int maxScroll = TerminalTitleLogic.scrollRange(textWidth, TerminalScreenLayout.TITLE_BOX_WIDTH);
        double offset = screen.animatedTitleOffset(index, maxScroll);
        int titleX = screen.left() + area.left() + 4;
        int titleY = screen.top() + cursor + 2;
        screen.drawClippedTitle(graphics, section.label(), titleX, titleY, offset);
        }

        for(int slot = 0; slot < section.slotCount(); ++slot) {
        int x = area.left() + slot % TerminalScreenLayout.MAIN_COLUMNS * TerminalScreenLayout.SLOT_SIZE;
        int y = slotY + slot / TerminalScreenLayout.MAIN_COLUMNS * TerminalScreenLayout.SLOT_SIZE;
        if (y + TerminalScreenLayout.SLOT_SIZE > viewportTop && y < viewportBottom) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, SLOT_TEXTURE, screen.left() + x, screen.top() + y, 0.0F, 0.0F, TerminalScreenLayout.SLOT_SIZE, TerminalScreenLayout.SLOT_SIZE, TerminalScreenLayout.SLOT_SIZE, TerminalScreenLayout.SLOT_SIZE);
        ItemStack stack;
        if (filterEditing) {
        stack = screen.filterSlotStack(index, slot);
        } else {
        stack = screen.visualRemotePreviewItems.getOrDefault(screen.key(index, slot), screen.remoteItems.getOrDefault(screen.key(index, slot), ItemStack.EMPTY));
        }

        if (!stack.isEmpty()) {
        int itemX = screen.left() + x + TerminalScreenLayout.ITEM_OFFSET;
        int itemY = screen.top() + y + TerminalScreenLayout.ITEM_OFFSET;
        graphics.renderItem(stack, itemX, itemY);
        screen.renderItemDecorations(graphics, stack, itemX, itemY);
        }

        if (screen.isInside(area, (double)mouseX, (double)mouseY) && mouseX >= screen.left() + x && mouseX < screen.left() + x + TerminalScreenLayout.SLOT_SIZE && mouseY >= screen.top() + y && mouseY < screen.top() + y + TerminalScreenLayout.SLOT_SIZE) {
        screen.hoveredRemote = new RemoteHit(index, slot, stack);
        }
        }
        }

        if (unavailable) {
        screen.drawUnavailable(graphics, section, area.left(), cursor, area.right(), bottom, mouseX, mouseY);
        }

        // Search Results is synthetic: it has no real inventory to filter or organize.
        if (!unavailable && !section.searchResults() && screen.view.advanced()) {
        int[] rects = screen.sectionButtonRects(cursor);
        int filterButtonLeft = rects[0];
        int filterButtonRight = rects[1];
        int organizeButtonLeft = rects[2];
        int organizeButtonRight = rects[3];
        int buttonY = rects[4];
        boolean organizeHovered = mouseX >= organizeButtonLeft && mouseX < organizeButtonRight && mouseY >= buttonY && mouseY < buttonY + SECTION_BUTTON_SIZE;
        boolean filterHovered = mouseX >= filterButtonLeft && mouseX < filterButtonRight && mouseY >= buttonY && mouseY < buttonY + SECTION_BUTTON_SIZE;
        if (organizeHovered) {
        screen.hoveredOrganizeSection = index;
        }

        if (filterHovered) {
        screen.hoveredFilterSection = index;
        }

        graphics.blit(RenderPipelines.GUI_TEXTURED, ORGANIZER_TEXTURE, organizeButtonLeft, buttonY, 0.0F, 0.0F, SECTION_BUTTON_SIZE, SECTION_BUTTON_SIZE, SECTION_BUTTON_SIZE, SECTION_BUTTON_SIZE);
        graphics.blit(RenderPipelines.GUI_TEXTURED, FILTER_TEXTURE, filterButtonLeft, buttonY, 0.0F, 0.0F, SECTION_BUTTON_SIZE, SECTION_BUTTON_SIZE, SECTION_BUTTON_SIZE, SECTION_BUTTON_SIZE);
        }

        cursor = bottom + 4;
        } else {
        cursor = bottom + 4;
        }
        }
        }

        if (screen.view.sections().isEmpty() && screen.view.notices().isEmpty()) {
        Component message = Component.translatable("screen.simplestoragemanager.no_inventories");
        List<FormattedCharSequence> lines = screen.font().split(message, Math.max(1, area.width() - 12));
        Objects.requireNonNull(screen.font());
        int lineHeight = 9;
        int firstY = area.top() + Math.max(0, (area.height() - lines.size() * lineHeight) / 2);
        int centerX = screen.left() + (area.left() + area.right()) / 2;

        for(int i = 0; i < lines.size(); ++i) {
        graphics.drawCenteredString(screen.font(), lines.get(i), centerX, screen.top() + firstY + i * lineHeight, -3092272);
        }
        }

    }

    static void drawUnavailable(StorageManagerGUIScreen screen, GuiGraphics graphics, TerminalViewPayload.Section section, int left, int top, int right, int bottom, int mouseX, int mouseY) {
        int sectionWidth = right - left + 1;
        int sectionHeight = bottom - top + 1;
        int background = -535490033;
        graphics.fill(screen.left() + left, screen.top() + top, screen.left() + right + 1, screen.top() + bottom + 1, background);
        graphics.enableScissor(screen.left() + left, screen.top() + top, screen.left() + right + 1, screen.top() + bottom + 1);

        for(int stripe = -sectionHeight / 3; stripe < sectionWidth; stripe += 10) {
        for(int y = top; y <= bottom; y += 3) {
        int x = left + stripe + (y - top) / 3;
        graphics.fill(screen.left() + x, screen.top() + y, screen.left() + x + 3, screen.top() + Math.min(y + 3, bottom + 1), -25787);
        }
        }

        graphics.disableScissor();
        String var10000;
        switch (section.connectionStatus()) {
        case BLOCK_REMOVED -> var10000 = "screen.simplestoragemanager.connection_lost";
        case CHUNK_UNLOADED -> var10000 = "screen.simplestoragemanager.chunk_unloaded";
        case DIMENSION_MISSING -> var10000 = "screen.simplestoragemanager.dimension_missing";
        case BASIC_UNAVAILABLE -> var10000 = "screen.simplestoragemanager.connection_lost";
        case AVAILABLE -> var10000 = "screen.simplestoragemanager.connection_lost";
        default -> throw new MatchException(null, null);
        }

        String key = var10000;
        Component message = Component.translatable(key, new Object[]{section.coordinate()});
        int maxWidth = Math.max(1, right - left - 12);
        List<FormattedCharSequence> lines = screen.font().split(message, maxWidth);
        int lineHeight = 9;
        int firstY = top + Math.max(0, (bottom - top + 1 - lines.size() * lineHeight) / 2);
        int textWidth = 0;

        for(FormattedCharSequence line : lines) {
        textWidth = Math.max(textWidth, screen.font().width(line));
        }

        int textLeft = left + (sectionWidth - Math.min(sectionWidth, textWidth + 8)) / 2;
        int textRight = textLeft + Math.min(sectionWidth, textWidth + 8);
        graphics.fill(screen.left() + textLeft, screen.top() + firstY - 2, screen.left() + textRight, screen.top() + firstY + lines.size() * lineHeight + 1, background);

        for(int i = 0; i < lines.size(); ++i) {
        graphics.drawCenteredString(screen.font(), lines.get(i), screen.left() + (left + right) / 2, screen.top() + firstY + i * lineHeight, -25787);
        }

        screen.drawDottedFrame(graphics, left, top, right, bottom, -25787);
        int iconSize = TerminalScreenLayout.ALERT_ICON_SIZE;
        int iconX = right - iconSize - 1;
        int iconY = top + 1;
        boolean hovered = screen.isPointInside(new TerminalScreenLayout.Point(iconX, iconY), iconSize, (double)mouseX, (double)mouseY);
        screen.hoveredUnavailableIcon |= hovered;
        ResourceLocation icon = hovered ? REPORT_HIGHLIGHTED_TEXTURE : REPORT_TEXTURE;
        graphics.blit(RenderPipelines.GUI_TEXTURED, icon, screen.left() + iconX, screen.top() + iconY, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize);

    }

    static void drawReplacementNotice(StorageManagerGUIScreen screen, GuiGraphics graphics, TerminalViewPayload.Notice notice, int left, int top, int right, int bottom, int mouseX, int mouseY) {
        graphics.fill(screen.left() + left + 2, screen.top() + top, screen.left() + right, screen.top() + bottom + 1, -535081689);
        screen.drawDottedFrame(graphics, left, top, right, bottom, -4849732);
        Component message = Component.translatable("screen.simplestoragemanager.replacement_notice", new Object[]{notice.pos().getX(), notice.pos().getY(), notice.pos().getZ()});
        int maxWidth = Math.max(1, right - left - 16);
        List<FormattedCharSequence> lines = screen.font().split(message, maxWidth);
        int lineHeight = 9;
        int firstY = top + Math.max(0, (bottom - top + 1 - lines.size() * lineHeight) / 2);

        for(int i = 0; i < lines.size(); ++i) {
        graphics.drawCenteredString(screen.font(), lines.get(i), screen.left() + (left + right) / 2, screen.top() + firstY + i * lineHeight, -4849732);
        }

        int crossX = right - 9;
        int crossY = top + 2;
        boolean hovered = mouseX >= screen.left() + crossX && mouseX < screen.left() + crossX + 7 && mouseY >= screen.top() + crossY && mouseY < screen.top() + crossY + 7;
        screen.hoveredNoticeDismiss |= hovered;
        ResourceLocation cross = hovered ? CROSS_HIGHLIGHTED_TEXTURE : CROSS_TEXTURE;
        graphics.blit(RenderPipelines.GUI_TEXTURED, cross, screen.left() + crossX, screen.top() + crossY, 0.0F, 0.0F, 7, 7, 7, 7);

    }

    static void renderStaticItems(StorageManagerGUIScreen screen, GuiGraphics graphics) {
        for(int i = 0; i < 4; ++i) {
        screen.renderSlotItem(graphics, screen.menu().slots.get(screen.menu().armorStart + i), screen.variant.armor()[i]);
        }

        screen.renderSlotItem(graphics, screen.menu().slots.get(screen.menu().offhandIndex), screen.variant.offhand());
        screen.renderSlotItem(graphics, screen.menu().slots.get(screen.menu().upgradeStart), screen.variant.upgrade3());
        screen.renderSlotItem(graphics, screen.menu().slots.get(screen.menu().upgradeStart + 1), screen.variant.upgrade2());
        screen.renderSlotItem(graphics, screen.menu().slots.get(screen.menu().upgradeStart + 2), screen.variant.upgrade1());

        for(int row = 0; row < 3; ++row) {
        for(int column = 0; column < TerminalScreenLayout.MAIN_COLUMNS; ++column) {
        screen.renderSlotItem(graphics, screen.menu().slots.get(screen.menu().mainInventoryStart + row * TerminalScreenLayout.MAIN_COLUMNS + column), new TerminalScreenLayout.Point(screen.variant.inventoryOrigin().x() + column * TerminalScreenLayout.SLOT_SIZE, screen.variant.inventoryOrigin().y() + row * TerminalScreenLayout.SLOT_SIZE));
        }
        }

        for(int column = 0; column < TerminalScreenLayout.MAIN_COLUMNS; ++column) {
        screen.renderSlotItem(graphics, screen.menu().slots.get(screen.menu().hotbarStart + column), new TerminalScreenLayout.Point(screen.variant.hotbarOrigin().x() + column * TerminalScreenLayout.SLOT_SIZE, screen.variant.hotbarOrigin().y()));
        }

    }

    static void renderCrafting(StorageManagerGUIScreen screen, GuiGraphics graphics) {
        for(int row = 0; row < 3; ++row) {
        for(int column = 0; column < 3; ++column) {
        screen.renderSlotItem(graphics, screen.menu().slots.get(screen.menu().craftingGridStart + row * 3 + column), new TerminalScreenLayout.Point(screen.variant.craftOrigin().x() + column * TerminalScreenLayout.SLOT_SIZE, screen.variant.craftOrigin().y() + row * TerminalScreenLayout.SLOT_SIZE));
        }
        }

        screen.renderSlotItem(graphics, screen.menu().slots.get(screen.menu().craftingResultIndex), screen.variant.result());

    }

    static void renderSlotItem(StorageManagerGUIScreen screen, GuiGraphics graphics, Slot slot, TerminalScreenLayout.Point point) {
        ItemStack stack = screen.visualPlayerPreviewItems.getOrDefault(slot.index, slot.getItem());
        if (!stack.isEmpty()) {
        graphics.renderItem(stack, screen.left() + point.x() + TerminalScreenLayout.ITEM_OFFSET, screen.top() + point.y() + TerminalScreenLayout.ITEM_OFFSET);
        screen.renderItemDecorations(graphics, stack, screen.left() + point.x() + TerminalScreenLayout.ITEM_OFFSET, screen.top() + point.y() + TerminalScreenLayout.ITEM_OFFSET);
        }

    }

    static void renderItemDecorations(StorageManagerGUIScreen screen, GuiGraphics graphics, ItemStack stack, int x, int y) {
        if (stack.getCount() <= 999) {
        graphics.renderItemDecorations(screen.font(), stack, x, y);
        } else {
        graphics.pose().pushMatrix();
        graphics.pose().translate((float)(x + 19), (float)(y + 9));
        graphics.pose().scale(0.65F, 0.65F);
        graphics.renderItemDecorations(screen.font(), stack, -19, -9);
        graphics.pose().popMatrix();
        }

    }

    static void drawDottedFrame(StorageManagerGUIScreen screen, GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        for(int x = left; x <= right; x += 4) {
        graphics.fill(screen.left() + x, screen.top() + top, screen.left() + Math.min(x + 2, right + 1), screen.top() + top + 1, color);
        graphics.fill(screen.left() + x, screen.top() + bottom, screen.left() + Math.min(x + 2, right + 1), screen.top() + bottom + 1, color);
        }

        for(int y = top; y <= bottom; y += 4) {
        graphics.fill(screen.left() + left, screen.top() + y, screen.left() + left + 1, screen.top() + Math.min(y + 2, bottom + 1), color);
        graphics.fill(screen.left() + right, screen.top() + y, screen.left() + right + 1, screen.top() + Math.min(y + 2, bottom + 1), color);
        }

    }

    static void renderLabels(StorageManagerGUIScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(screen.font(), screen.titleComp(), screen.titleX(), screen.titleY(), VANILLA_TITLE_COLOR, false);
        if (screen.view.advanced()) {
        graphics.drawString(screen.font(), Component.literal(ADVANCED_MARK).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), screen.titleX() + screen.font().width(screen.titleComp()), screen.titleY(), MENU_TITLE_COLOR, false);
        }

        if (!screen.view.ownerName().getString().isEmpty()) {
        graphics.pose().pushMatrix();
        Matrix3x2fStack var10000 = graphics.pose();
        float var10001 = (float)screen.titleX();
        int var4 = screen.titleY();
        Objects.requireNonNull(screen.font());
        var10000.translate(var10001, (float)(var4 + 9 + 2));
        graphics.pose().scale(OWNER_NAME_SCALE, OWNER_NAME_SCALE);
        graphics.drawString(screen.font(), Component.literal(screen.view.ownerName().getString()).withStyle(Style.EMPTY.withBold(true).withItalic(true)), 0, 0, 0xFF404040, false);
        graphics.pose().popMatrix();
        }

    }

}
