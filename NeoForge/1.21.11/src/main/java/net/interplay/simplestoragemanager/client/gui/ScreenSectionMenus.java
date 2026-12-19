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
final class ScreenSectionMenus {
    private ScreenSectionMenus() { }

    static int[] sectionButtonRects(StorageManagerGUIScreen screen, int top) {
        TerminalScreenLayout.Variant variant = screen.variant;
        int leftPos = screen.left();
        int topPos = screen.top();
TerminalScreenLayout.Rect main = variant.mainArea();
        int buttonY = topPos + top + 2;
        int organizeButtonRight = leftPos + main.right() - 2;
        int organizeButtonLeft = organizeButtonRight - SECTION_BUTTON_SIZE;
        int filterButtonRight = organizeButtonLeft - 2;
        int filterButtonLeft = filterButtonRight - SECTION_BUTTON_SIZE;
        return new int[]{filterButtonLeft, filterButtonRight, organizeButtonLeft, organizeButtonRight, buttonY};
    }

    static SectionButtonHit sectionButtonHit(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        TerminalScreenLayout.Variant variant = screen.variant;
TerminalScreenLayout.Rect area = variant.contentArea();
        if (!screen.isInside(area, mouseX, mouseY)) return null;
        if (!screen.view.advanced()) return null;
        int cursor = area.top() + 2 - screen.view.scrollOffset();
        for (ClientLayoutEntry entry : ScreenHover.layoutEntries(screen)) {
            if (entry.notice() != null) {
                cursor += screen.sectionHeight(entry.notice().slotCount());
                continue;
            }
            TerminalViewPayload.Section section = entry.section();
            int rows = Math.max(1, (section.slotCount() + 8) / 9);
            int top = cursor;
            int slotY = top + 12;
            int bottom = slotY + rows * SLOT_SIZE + 2;
            // Os botÃµes sÃ³ existem quando o inventÃ¡rio estÃ¡ disponÃ­vel.
            if (section.connectionStatus() == ConnectionStatus.AVAILABLE && !section.searchResults()) {
                int[] rects = sectionButtonRects(screen, top);
                int filterButtonLeft = rects[0], filterButtonRight = rects[1];
                int organizeButtonLeft = rects[2], organizeButtonRight = rects[3], buttonY = rects[4];

                boolean organizeHovered = mouseX >= organizeButtonLeft && mouseX < organizeButtonRight
                        && mouseY >= buttonY && mouseY < buttonY + SECTION_BUTTON_SIZE;
                boolean filterHovered = mouseX >= filterButtonLeft && mouseX < filterButtonRight
                        && mouseY >= buttonY && mouseY < buttonY + SECTION_BUTTON_SIZE;

                if (organizeHovered) return new SectionButtonHit(entry.sectionIndex(), SECTION_BUTTON_ORGANIZE);
                if (filterHovered) return new SectionButtonHit(entry.sectionIndex(), SECTION_BUTTON_FILTER);
            }
            cursor = bottom + 4;
        }
        return null;
    }

    static void handleSectionButtonClick(StorageManagerGUIScreen screen, int button) {
        net.minecraft.client.Minecraft minecraft = screen.mc();
if (button != 0) return;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        // No additional functionality - just play the click sound
    }

    static void openSectionMenu(StorageManagerGUIScreen screen, int sourceButton, int sourceSection, double mouseX, double mouseY) {
        boolean sectionMenuOpen = screen.sectionMenuOpen;
        int sectionMenuSourceButton = screen.sectionMenuSourceButton;
        int sectionMenuSourceSection = screen.sectionMenuSourceSection;
        int sectionMenuX = screen.sectionMenuX;
        int sectionMenuY = screen.sectionMenuY;
screen.sectionMenuOpen = true;
        screen.sectionMenuSourceButton = sourceButton;
        screen.sectionMenuSourceSection = sourceSection;
        screen.sectionMenuX = (int) Math.round(mouseX) + SECTION_MENU_OFFSET_X;
        screen.sectionMenuY = (int) Math.round(mouseY) + SECTION_MENU_OFFSET_Y;
    }

    static void closeSectionMenu(StorageManagerGUIScreen screen) {
        boolean sectionMenuOpen = screen.sectionMenuOpen;
screen.sectionMenuOpen = false;
    }

    static void toggleFilterEditMode(StorageManagerGUIScreen screen, int section) {
        final Set<Integer> filterEditSections = screen.filterEditSections;
if (section < 0 || section >= screen.view.sections().size()) return;
        if (screen.view.sections().get(section).connectionStatus() != ConnectionStatus.AVAILABLE) return;
        if (filterEditSections.contains(section)) {
            saveFilter(screen, section);
        } else {
            startFilterEdit(screen, section);
        }
    }

    static void startFilterEdit(StorageManagerGUIScreen screen, int section) {
        final Map<Integer, List<ItemStack>> filterEditItems = screen.filterEditItems;
        final Set<Integer> filterEditSections = screen.filterEditSections;
        final Map<Integer, Integer> filterSectionMode = screen.filterSectionMode;
        net.minecraft.client.Minecraft minecraft = screen.mc();
TerminalViewPayload.Section sectionView = screen.view.sections().get(section);
        filterEditSections.add(section);
        List<ItemStack> working = new ArrayList<>(sectionView.filterItems().size());
        for (ItemStack stack : sectionView.filterItems()) working.add(stack.copy());
        filterEditItems.put(section, working);
        filterSectionMode.putIfAbsent(section, sectionView.filterAllow() ? 0 : 1);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    static void saveFilter(StorageManagerGUIScreen screen, int section) {
        final Map<Integer, List<ItemStack>> filterEditItems = screen.filterEditItems;
        final Set<Integer> filterEditSections = screen.filterEditSections;
        final Map<Integer, Integer> filterSectionMode = screen.filterSectionMode;
        net.minecraft.client.Minecraft minecraft = screen.mc();
TerminalViewPayload.Section sectionView = screen.view.sections().get(section);
        List<ItemStack> saved = sectionView.filterItems();
        List<ItemStack> current = filterEditItems.getOrDefault(section, List.of());
        int savedMode = sectionView.filterAllow() ? 0 : 1;
        int currentMode = filterSectionMode.getOrDefault(section, savedMode);
        // Sem alteraÃ§Ãµes nos itens nem na opÃ§Ã£o do dropdown: apenas desativa, nada a salvar.
        if (filterListsEqual(screen, current, saved) && currentMode == savedMode) {
            filterEditSections.remove(section);
            filterEditItems.remove(section);
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return;
        }
        ClientPacketDistributor.sendToServer(new TerminalFilterSavePayload(section, currentMode,
                current.stream().map(ItemStack::copy).filter(stack -> !stack.isEmpty()).toList()));
        filterEditSections.remove(section);
        filterEditItems.remove(section);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    static boolean filterListsEqual(StorageManagerGUIScreen screen, List<ItemStack> a, List<ItemStack> b) {
if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            ItemStack left = a.get(i);
            ItemStack right = b.get(i);
            if (left.isEmpty() && right.isEmpty()) continue;
            if (left.isEmpty() || right.isEmpty()) return false;
            if (left.getCount() != right.getCount()) return false;
            if (!InventoryFilterLogic.matchesFilterItem(left, right)) return false;
        }
        return true;
    }

    static void handleFilterSlotClick(StorageManagerGUIScreen screen, int section, int slot, int button) {
        final Map<Integer, List<ItemStack>> filterEditItems = screen.filterEditItems;
        final Set<Integer> filterEditSections = screen.filterEditSections;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
if (button != 0 && button != 1) return;
        if (!filterEditSections.contains(section)) return;
        ItemStack carried = menu.getCarried();
        List<ItemStack> items = new ArrayList<>(filterEditItems.getOrDefault(section, List.of()));
        while (items.size() <= slot) items.add(ItemStack.EMPTY);
        boolean slotHas = !items.get(slot).isEmpty();
        if (carried.isEmpty()) {
            if (slotHas) items.set(slot, ItemStack.EMPTY);
        } else {
            // Cria uma cÃ³pia de uma unidade sem consumir o cursor nem tocar no inventÃ¡rio fÃ­sico.
            items.set(slot, InventoryFilterLogic.filterCopy(carried));
        }
        filterEditItems.put(section, items);
    }

    static void clearFilterSlot(StorageManagerGUIScreen screen, int section, int slot) {
        final Map<Integer, List<ItemStack>> filterEditItems = screen.filterEditItems;
        final Set<Integer> filterEditSections = screen.filterEditSections;
if (!filterEditSections.contains(section)) return;
        List<ItemStack> items = filterEditItems.get(section);
        if (items == null) return;
        while (items.size() <= slot) items.add(ItemStack.EMPTY);
        items.set(slot, ItemStack.EMPTY);
        filterEditItems.put(section, items);
    }

    static boolean isFilterEditing(StorageManagerGUIScreen screen, int section) {
        final Set<Integer> filterEditSections = screen.filterEditSections;
return filterEditSections.contains(section);
    }

    static ItemStack filterSlotStack(StorageManagerGUIScreen screen, int section, int slot) {
        final Map<Integer, List<ItemStack>> filterEditItems = screen.filterEditItems;
List<ItemStack> items = filterEditItems.get(section);
        if (items == null || slot < 0 || slot >= items.size()) return ItemStack.EMPTY;
        return items.get(slot);
    }

    static void selectSectionMenuOption(StorageManagerGUIScreen screen, int sourceButton, int option) {
        final Map<Integer, Integer> filterSectionMode = screen.filterSectionMode;
        boolean sectionMenuOpen = screen.sectionMenuOpen;
        int sectionMenuSourceSection = screen.sectionMenuSourceSection;
        final Map<Integer, Integer> sectionSelectedOrganize = screen.sectionSelectedOrganize;
        net.minecraft.client.Minecraft minecraft = screen.mc();
if (sourceButton == SECTION_BUTTON_ORGANIZE) {
            sectionSelectedOrganize.put(sectionMenuSourceSection, option);
        } else if (sectionMenuSourceSection >= 0) {
            filterSectionMode.put(sectionMenuSourceSection, option);
        }
        screen.sectionMenuOpen = false;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    static int sectionMenuSelectedOrganizeFor(StorageManagerGUIScreen screen, int section) {
        final Map<Integer, Integer> sectionSelectedOrganize = screen.sectionSelectedOrganize;
Integer selected = sectionSelectedOrganize.get(section);
        return selected == null ? 0 : selected;
    }

    static int sectionMenuSelectedFor(StorageManagerGUIScreen screen, int sourceButton) {
        final Map<Integer, Integer> filterSectionMode = screen.filterSectionMode;
        int sectionMenuSourceSection = screen.sectionMenuSourceSection;
if (sourceButton == SECTION_BUTTON_ORGANIZE) {
            // Primeira opÃ§Ã£o Ã© o padrÃ£o quando nada foi selecionado ainda.
            return sectionMenuSelectedOrganizeFor(screen, sectionMenuSourceSection);
        }
        int section = sectionMenuSourceSection;
        if (section >= 0 && section < screen.view.sections().size()) {
            Integer edited = filterSectionMode.get(section);
            if (edited != null) return edited;
            return screen.view.sections().get(section).filterAllow() ? 0 : 1;
        }
        return 0;
    }

    static int sectionMenuLineCount(StorageManagerGUIScreen screen, int sourceButton) {
if (sourceButton == SECTION_BUTTON_ORGANIZE) {
            // A primeira linha Ã© o tÃ­tulo ("Organizar por:"), nÃ£o selecionÃ¡vel; as demais sÃ£o as opÃ§Ãµes.
            return SECTION_MENU_ORGANIZE_OPTION_COUNT + 1;
        }
        // A primeira linha Ã© o tÃ­tulo ("Tipo de Filtro:"), nÃ£o selecionÃ¡vel; as demais sÃ£o as opÃ§Ãµes.
        return FILTER_MENU_ITEM_COUNT + 1;
    }

    static boolean sectionMenuLineSelectable(StorageManagerGUIScreen screen, int sourceButton, int line) {
// A primeira linha (tÃ­tulo) de qualquer menu nÃ£o Ã© selecionÃ¡vel; as demais sÃ£o opÃ§Ãµes.
        return line > 0;
    }

    static MutableComponent sectionMenuLine(StorageManagerGUIScreen screen, int sourceButton, int line) {
        net.minecraft.client.gui.Font font = screen.font();
if (sourceButton == SECTION_BUTTON_ORGANIZE && line == 0) {
            return Component.translatable("gui.simplestoragemanager.storage_manager_gui.organize_by")
                    .withStyle(Style.EMPTY.withColor(MENU_TITLE_COLOR));
        }
        if (sourceButton == SECTION_BUTTON_FILTER && line == 0) {
            return Component.translatable("gui.simplestoragemanager.storage_manager_gui.filter_type")
                    .withStyle(Style.EMPTY.withColor(MENU_TITLE_COLOR));
        }
        int option = line - 1;
        MutableComponent text = Component.translatable(sectionMenuTranslationKey(screen, sourceButton, option));
        int spaceWidth = font.width(" ");
        int checkmarkWidth = font.width(Component.literal(MENU_CHECK_MARK));
        int reservedWidth = checkmarkWidth + spaceWidth;
        int selected = sectionMenuSelectedFor(screen, sourceButton);
        boolean isSelected = option == selected;
        // Checkmark em negrito apenas na opÃ§Ã£o selecionada.
        String prefix = isSelected
                ? MENU_CHECK_MARK + " "
                : " ".repeat(Math.max(1, (int) Math.ceil((double) reservedWidth / spaceWidth)));
        MutableComponent prefixComponent = Component.literal(prefix);
        if (isSelected) {
            prefixComponent = prefixComponent.withStyle(Style.EMPTY.withBold(true));
        }
        MutableComponent lineComponent = prefixComponent.append(text);
        int color = isSelected ? MENU_OPTION_COLOR : MENU_OPTION_COLOR_UNSELECTED;
        return lineComponent.withStyle(Style.EMPTY.withColor(color));
    }

    static String sectionMenuTranslationKey(StorageManagerGUIScreen screen, int sourceButton, int option) {
if (sourceButton == SECTION_BUTTON_ORGANIZE) {
            return switch (option) {
                case 0 -> "gui.simplestoragemanager.storage_manager_gui.organize_by_name";
                case 1 -> "gui.simplestoragemanager.storage_manager_gui.organize_by_quantity";
                case 2 -> "gui.simplestoragemanager.storage_manager_gui.organize_by_item_type";
                case 3 -> "gui.simplestoragemanager.storage_manager_gui.organize_by_mod";
                default -> "";
            };
        }
        return switch (option) {
            case 0 -> "gui.simplestoragemanager.storage_manager_gui.filter_allow";
            case 1 -> "gui.simplestoragemanager.storage_manager_gui.filter_deny";
            default -> "";
        };
    }

    static int sectionMenuOptionAt(StorageManagerGUIScreen screen, double mouseX, double mouseY, int sourceButton) {
        int sectionMenuX = screen.sectionMenuX;
        int sectionMenuY = screen.sectionMenuY;
        net.minecraft.client.gui.Font font = screen.font();
        net.minecraft.client.Minecraft minecraft = screen.mc();
List<MutableComponent> lines = new ArrayList<>();
        int widest = 0;
        for (int line = 0; line < sectionMenuLineCount(screen, sourceButton); line++) {
            if (!sectionMenuLineSelectable(screen, sourceButton, line)) continue;
            MutableComponent menuLine = sectionMenuLine(screen, sourceButton, line);
            lines.add(menuLine);
            widest = Math.max(widest, font.width(menuLine));
        }
        int menuWidth = Math.max(1, widest + 4);
        int lineHeight = font.lineHeight;
        for (int line = 0; line < sectionMenuLineCount(screen, sourceButton); line++) {
            if (!sectionMenuLineSelectable(screen, sourceButton, line)) continue;
            MutableComponent menuLine = sectionMenuLine(screen, sourceButton, line);
            List<net.minecraft.util.FormattedCharSequence> split = font.split(menuLine, menuWidth);
            if (!split.isEmpty()) {
                int left = sectionMenuX;
                int top = sectionMenuY + line * lineHeight;
                int right = left + font.width(split.get(0));
                int bottom = top + lineHeight;
                // O Ãºltimo pixel vertical de cada linha ainda pertence a essa linha,
                // entÃ£o o hit-test Ã© inclusivo no eixo Y (mouseY <= bottom).
                if (mouseX >= left && mouseX < right && mouseY >= top && mouseY <= bottom) {
                    return line - 1;
                }
            }
        }
        return -1;
    }

    static void renderSectionMenu(StorageManagerGUIScreen screen, GuiGraphics graphics, int mouseX, int mouseY, int sourceButton) {
        net.minecraft.client.gui.Font font = screen.font();
        net.minecraft.client.Minecraft minecraft = screen.mc();
List<MutableComponent> lines = new ArrayList<>();
        int widest = 0;
        for (int line = 0; line < sectionMenuLineCount(screen, sourceButton); line++) {
            MutableComponent menuLine = sectionMenuLine(screen, sourceButton, line);
            lines.add(menuLine);
            widest = Math.max(widest, font.width(menuLine));
        }
        // Use the standard Minecraft tooltip path (with the terminal ItemStack) so client-side
        // tooltip mods such as Legendary Tooltips can treat this exactly like a normal tooltip.
        // DefaultTooltipPositioner adds (+12, -12); compensate so the menu still opens 10 px
        // below/right of the clicked filter/organize button.
        graphics.setComponentTooltipForNextFrame(font, lines, screen.sectionMenuX - 12,
                screen.sectionMenuY + 12, screen.menu().terminalStack());
    }

    static boolean handleSectionMenuClick(StorageManagerGUIScreen screen, double mouseX, double mouseY, int button, int sourceButton) {
int option = sectionMenuOptionAt(screen, mouseX, mouseY, sourceButton);
        if (option >= 0 && (button == 0 || button == 1)) {
            selectSectionMenuOption(screen, sourceButton, option);
            return true;
        }
        closeSectionMenu(screen);
        return true;
    }

}

