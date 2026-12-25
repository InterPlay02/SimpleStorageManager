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
import net.interplay.simplestoragemanager.integration.LegendaryTooltipsCompat;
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
final class ScreenSectionMenus {
    private ScreenSectionMenus() { }

    static int[] sectionButtonRects(StorageManagerGUIScreen screen, int top) {
        TerminalScreenLayout.Rect main = screen.variant.mainArea();
        int buttonY = screen.top() + top + 2;
        int organizeButtonRight = screen.left() + main.right() - 2;
        int organizeButtonLeft = organizeButtonRight - SECTION_BUTTON_SIZE;
        int filterButtonRight = organizeButtonLeft - 2;
        int filterButtonLeft = filterButtonRight - SECTION_BUTTON_SIZE;
        return new int[]{filterButtonLeft, filterButtonRight, organizeButtonLeft, organizeButtonRight, buttonY};

    }

    static SectionButtonHit sectionButtonHit(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        TerminalScreenLayout.Rect area = screen.variant.contentArea();
        if (!screen.isInside(area, mouseX, mouseY)) {
        return null;
        } else if (!screen.view.advanced()) {
        return null;
        } else {
        int cursor = area.top() + 2 - screen.view.scrollOffset();

        for(ClientLayoutEntry entry : screen.layoutEntries()) {
        if (entry.notice() != null) {
        cursor += screen.sectionHeight(entry.notice().slotCount());
        } else {
        TerminalViewPayload.Section section = entry.section();
        int rows = Math.max(1, (section.slotCount() + TerminalScreenLayout.MAIN_COLUMNS - 1) / TerminalScreenLayout.MAIN_COLUMNS);
        int slotY = cursor + 12;
        int bottom = slotY + rows * TerminalScreenLayout.SLOT_SIZE + 2;
        if (section.connectionStatus() == ConnectionStatus.AVAILABLE && !section.searchResults()) {
        int[] rects = screen.sectionButtonRects(cursor);
        int filterButtonLeft = rects[0];
        int filterButtonRight = rects[1];
        int organizeButtonLeft = rects[2];
        int organizeButtonRight = rects[3];
        int buttonY = rects[4];
        boolean organizeHovered = mouseX >= (double)organizeButtonLeft && mouseX < (double)organizeButtonRight && mouseY >= (double)buttonY && mouseY < (double)(buttonY + SECTION_BUTTON_SIZE);
        boolean filterHovered = mouseX >= (double)filterButtonLeft && mouseX < (double)filterButtonRight && mouseY >= (double)buttonY && mouseY < (double)(buttonY + SECTION_BUTTON_SIZE);
        if (organizeHovered) {
        return new SectionButtonHit(entry.sectionIndex(), SECTION_BUTTON_ORGANIZE);
        }

        if (filterHovered) {
        return new SectionButtonHit(entry.sectionIndex(), SECTION_BUTTON_FILTER);
        }
        }

        cursor = bottom + 4;
        }
        }

        return null;
        }

    }

    static void handleSectionButtonClick(StorageManagerGUIScreen screen, int button) {
        if (button == 0) {
        screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }

    }

    static void openSectionMenu(StorageManagerGUIScreen screen, int sourceButton, int sourceSection, double mouseX, double mouseY) {
        screen.sectionMenuOpen = true;
        screen.sectionMenuSourceButton = sourceButton;
        screen.sectionMenuSourceSection = sourceSection;
        screen.sectionMenuX = (int)Math.round(mouseX) + SECTION_MENU_OFFSET_X;
        screen.sectionMenuY = (int)Math.round(mouseY) + SECTION_MENU_OFFSET_Y;

    }

    static void closeSectionMenu(StorageManagerGUIScreen screen) {
        screen.sectionMenuOpen = false;

    }

    static void toggleFilterEditMode(StorageManagerGUIScreen screen, int section) {
        if (section >= 0 && section < screen.view.sections().size()) {
        if ((screen.view.sections().get(section)).connectionStatus() == ConnectionStatus.AVAILABLE) {
        if (screen.filterEditSections.contains(section)) {
        screen.saveFilter(section);
        } else {
        screen.startFilterEdit(section);
        }

        }
        }

    }

    static void startFilterEdit(StorageManagerGUIScreen screen, int section) {
        TerminalViewPayload.Section sectionView = screen.view.sections().get(section);
        screen.filterEditSections.add(section);
        List<ItemStack> working = new ArrayList<>(sectionView.filterItems().size());

        for(ItemStack stack : sectionView.filterItems()) {
        working.add(stack.copy());
        }

        screen.filterEditItems.put(section, working);
        screen.filterSectionMode.putIfAbsent(section, sectionView.filterAllow() ? 0 : 1);
        screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));

    }

    static void saveFilter(StorageManagerGUIScreen screen, int section) {
        TerminalViewPayload.Section sectionView = screen.view.sections().get(section);
        List<ItemStack> saved = sectionView.filterItems();
        List<ItemStack> current = screen.filterEditItems.getOrDefault(section, List.of());
        int savedMode = sectionView.filterAllow() ? 0 : 1;
        int currentMode = screen.filterSectionMode.getOrDefault(section, savedMode);
        if (ScreenSectionMenus.filterListsEqual(screen, current, saved) && currentMode == savedMode) {
        screen.filterEditSections.remove(section);
        screen.filterEditItems.remove(section);
        screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        } else {
        ClientPlayNetworking.send(new TerminalFilterSavePayload(section, currentMode, current.stream().map(ItemStack::copy).filter((stack) -> !stack.isEmpty()).toList()));
        screen.filterEditSections.remove(section);
        screen.filterEditItems.remove(section);
        screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }

    }

    static boolean filterListsEqual(StorageManagerGUIScreen screen, List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) {
        return false;
        } else {
        for(int i = 0; i < a.size(); ++i) {
        ItemStack left = a.get(i);
        ItemStack right = b.get(i);
        if (!left.isEmpty() || !right.isEmpty()) {
        if (left.isEmpty() || right.isEmpty()) {
        return false;
        }

        if (left.getCount() != right.getCount()) {
        return false;
        }

        if (!InventoryFilterLogic.matchesFilterItem(left, right)) {
        return false;
        }
        }
        }

        return true;
        }

    }

    static void handleFilterSlotClick(StorageManagerGUIScreen screen, int section, int slot, int button) {
        if (button == 0 || button == 1) {
        if (screen.filterEditSections.contains(section)) {
        ItemStack carried = screen.menu().getCarried();
        List<ItemStack> items = new ArrayList<>(screen.filterEditItems.getOrDefault(section, List.of()));

        while(items.size() <= slot) {
        items.add(ItemStack.EMPTY);
        }

        boolean slotHas = !(items.get(slot)).isEmpty();
        if (carried.isEmpty()) {
        if (slotHas) {
        items.set(slot, ItemStack.EMPTY);
        }
        } else {
        items.set(slot, InventoryFilterLogic.filterCopy(carried));
        }

        screen.filterEditItems.put(section, items);
        }
        }

    }

    static void clearFilterSlot(StorageManagerGUIScreen screen, int section, int slot) {
        if (screen.filterEditSections.contains(section)) {
        List<ItemStack> items = screen.filterEditItems.get(section);
        if (items != null) {
        while(items.size() <= slot) {
        items.add(ItemStack.EMPTY);
        }

        items.set(slot, ItemStack.EMPTY);
        screen.filterEditItems.put(section, items);
        }
        }

    }

    static boolean isFilterEditing(StorageManagerGUIScreen screen, int section) {
        return screen.filterEditSections.contains(section);

    }

    static ItemStack filterSlotStack(StorageManagerGUIScreen screen, int section, int slot) {
        List<ItemStack> items = screen.filterEditItems.get(section);
        return items != null && slot >= 0 && slot < items.size() ? items.get(slot) : ItemStack.EMPTY;

    }

    static void selectSectionMenuOption(StorageManagerGUIScreen screen, int sourceButton, int option) {
        if (sourceButton == SECTION_BUTTON_ORGANIZE) {
        screen.sectionSelectedOrganize.put(screen.sectionMenuSourceSection, option);
        } else if (screen.sectionMenuSourceSection >= 0) {
        screen.filterSectionMode.put(screen.sectionMenuSourceSection, option);
        }

        screen.sectionMenuOpen = false;
        screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));

    }

    static int sectionMenuSelectedOrganizeFor(StorageManagerGUIScreen screen, int section) {
        Integer selected = screen.sectionSelectedOrganize.get(section);
        return selected == null ? 0 : selected;

    }

    static int sectionMenuSelectedFor(StorageManagerGUIScreen screen, int sourceButton) {
        if (sourceButton == SECTION_BUTTON_ORGANIZE) {
        return screen.sectionMenuSelectedOrganizeFor(screen.sectionMenuSourceSection);
        } else {
        int section = screen.sectionMenuSourceSection;
        if (section >= 0 && section < screen.view.sections().size()) {
        Integer edited = screen.filterSectionMode.get(section);
        if (edited != null) {
        return edited;
        } else {
        return (screen.view.sections().get(section)).filterAllow() ? 0 : 1;
        }
        } else {
        return 0;
        }
        }

    }

    static int sectionMenuLineCount(StorageManagerGUIScreen screen, int sourceButton) {
        return sourceButton == SECTION_BUTTON_ORGANIZE ? 1 + SECTION_MENU_ORGANIZE_OPTION_COUNT : 1 + FILTER_MENU_ITEM_COUNT;

    }

    static boolean sectionMenuLineSelectable(StorageManagerGUIScreen screen, int sourceButton, int line) {
        return line > 0;

    }

    static MutableComponent sectionMenuLine(StorageManagerGUIScreen screen, int sourceButton, int line) {
        if (sourceButton == SECTION_BUTTON_ORGANIZE && line == 0) {
        return Component.translatable("gui.simplestoragemanager.storage_manager_gui.organize_by").withStyle(Style.EMPTY.withColor(MENU_TITLE_COLOR));
        } else if (sourceButton == SECTION_BUTTON_FILTER && line == 0) {
        return Component.translatable("gui.simplestoragemanager.storage_manager_gui.filter_type").withStyle(Style.EMPTY.withColor(MENU_TITLE_COLOR));
        } else {
        int option = line - 1;
        MutableComponent text = Component.translatable(screen.sectionMenuTranslationKey(sourceButton, option));
        int spaceWidth = screen.font().width(" ");
        int checkmarkWidth = screen.font().width(Component.literal(MENU_CHECK_MARK));
        int reservedWidth = checkmarkWidth + spaceWidth;
        int selected = screen.sectionMenuSelectedFor(sourceButton);
        boolean isSelected = option == selected;
        String prefix = isSelected ? MENU_CHECK_MARK + " " : " ".repeat(Math.max(1, (int)Math.ceil((double)reservedWidth / (double)spaceWidth)));
        MutableComponent prefixComponent = Component.literal(prefix);
        if (isSelected) {
        prefixComponent = prefixComponent.withStyle(Style.EMPTY.withBold(true));
        }

        MutableComponent lineComponent = prefixComponent.append(text);
        int color = isSelected ? MENU_OPTION_COLOR : MENU_OPTION_COLOR_UNSELECTED;
        return lineComponent.withStyle(Style.EMPTY.withColor(color));
        }

    }

    static String sectionMenuTranslationKey(StorageManagerGUIScreen screen, int sourceButton, int option) {
        if (sourceButton == SECTION_BUTTON_ORGANIZE) {
        String var3;
        switch (option) {
        case 0 -> var3 = "gui.simplestoragemanager.storage_manager_gui.organize_by_name";
        case 1 -> var3 = "gui.simplestoragemanager.storage_manager_gui.organize_by_quantity";
        case 2 -> var3 = "gui.simplestoragemanager.storage_manager_gui.organize_by_item_type";
        case 3 -> var3 = "gui.simplestoragemanager.storage_manager_gui.organize_by_mod";
        default -> var3 = "";
        }

        return var3;
        } else {
        String var10000;
        switch (option) {
        case 0 -> var10000 = "gui.simplestoragemanager.storage_manager_gui.filter_allow";
        case 1 -> var10000 = "gui.simplestoragemanager.storage_manager_gui.filter_deny";
        default -> var10000 = "";
        }

        return var10000;
        }

    }

    static int sectionMenuOptionAt(StorageManagerGUIScreen screen, double mouseX, double mouseY, int sourceButton) {
        List<MutableComponent> lines = new ArrayList<>();
        int widest = 0;

        for(int line = 0; line < screen.sectionMenuLineCount(sourceButton); ++line) {
        if (screen.sectionMenuLineSelectable(sourceButton, line)) {
        MutableComponent menuLine = screen.sectionMenuLine(sourceButton, line);
        lines.add(menuLine);
        widest = Math.max(widest, screen.font().width(menuLine));
        }
        }

        int menuWidth = Math.max(1, widest + 4);
        Objects.requireNonNull(screen.font());
        int lineHeight = 9;

        for(int line = 0; line < screen.sectionMenuLineCount(sourceButton); ++line) {
        if (screen.sectionMenuLineSelectable(sourceButton, line)) {
        MutableComponent menuLine = screen.sectionMenuLine(sourceButton, line);
        List<FormattedCharSequence> split = screen.font().split(menuLine, menuWidth);
        if (!split.isEmpty()) {
        int left = screen.sectionMenuX;
        int top = screen.sectionMenuY + line * lineHeight;
        int right = left + screen.font().width(split.get(0));
        int bottom = top + lineHeight;
        if (mouseX >= (double)left && mouseX < (double)right && mouseY >= (double)top && mouseY <= (double)bottom) {
        return line - 1;
        }
        }
        }
        }

        return -1;

    }

    static void renderSectionMenu(StorageManagerGUIScreen screen, GuiGraphics graphics, int mouseX, int mouseY, int sourceButton) {
        List<MutableComponent> lines = new ArrayList<>();
        int widest = 0;

        for(int line = 0; line < screen.sectionMenuLineCount(sourceButton); ++line) {
        MutableComponent menuLine = screen.sectionMenuLine(sourceButton, line);
        lines.add(menuLine);
        widest = Math.max(widest, screen.font().width(menuLine));
        }

        // Caminho padrão de componentes do Minecraft com o ItemStack do terminal
        // associado (ver LegendaryTooltipsCompat), para o Legendary Tooltips desenhar a
        // borda do menu sem trocar o texto pelas linhas do item — mesmo comportamento
        // da versão NeoForge 1.21.11.
        // O DefaultTooltipPositioner soma (+12, -12); compensamos para o menu continuar
        // abrindo 10 px abaixo/à direita do botão de filtro/organizar clicado.
        LegendaryTooltipsCompat.setCustomTooltip(graphics, screen.font(), new ArrayList<>(lines),
                screen.sectionMenuX - 12, screen.sectionMenuY + 12, screen.menu().terminalStack());

    }

    static boolean handleSectionMenuClick(StorageManagerGUIScreen screen, double mouseX, double mouseY, int button, int sourceButton) {
        int option = screen.sectionMenuOptionAt(mouseX, mouseY, sourceButton);
        if (option < 0 || button != 0 && button != 1) {
        screen.closeSectionMenu();
        return true;
        } else {
        screen.selectSectionMenuOption(sourceButton, option);
        return true;
        }

    }

}
