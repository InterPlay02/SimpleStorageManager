package net.interplay.simplestoragemanager.client.gui;

import org.joml.Vector2i;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.interplay.simplestoragemanager.network.TerminalStorageClickPayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewPayload;
import net.interplay.simplestoragemanager.network.TerminalConnectionStatusPayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;
import net.interplay.simplestoragemanager.network.TerminalViewRequestPayload;
import net.interplay.simplestoragemanager.logic.TerminalScaleChoice;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModScreens;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

    public class StorageManagerGUIScreen extends AbstractContainerScreen<StorageManagerGUIMenu>
        implements SimplestoragemanagerModScreens.ScreenAccessor {
    static final ResourceLocation SMALL_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/storage_manager_gui.png");
    static final ResourceLocation BIG_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/storage_manager_gui_big.png");
    static final ResourceLocation SLOT_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/slot.png");
    static final ResourceLocation SCROLLER_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/scroller.png");
    static final ResourceLocation SCROLLER_DISABLED_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/scroller_disabled.png");
    static final ResourceLocation CROSS_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/cross_button.png");
    static final ResourceLocation CROSS_HIGHLIGHTED_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/cross_button_highlighted.png");
    static final ResourceLocation LOCKED_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/locked_button.png");
    static final ResourceLocation LOCKED_HIGHLIGHTED_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/locked_button_highlighted.png");
    static final ResourceLocation UNLOCKED_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/unlocked_button.png");
    static final ResourceLocation UNLOCKED_HIGHLIGHTED_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/unlocked_button_highlighted.png");
    static final ResourceLocation REPORT_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/report_button.png");
    static final ResourceLocation REPORT_HIGHLIGHTED_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/report_button_highlighted.png");
    static final ResourceLocation ORGANIZER_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/organizer.png");
    static final ResourceLocation FILTER_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/filter.png");
    static final int SLOT_SIZE = TerminalScreenLayout.SLOT_SIZE;
    static final int SECTION_BUTTON_SIZE = 10;
    static final int SECTION_BUTTON_NONE = 0;
    static final int SECTION_BUTTON_ORGANIZE = 1;
    static final int SECTION_BUTTON_FILTER = 2;
    static final int SECTION_MENU_ORGANIZE_OPTION_COUNT = 4;
    static final int FILTER_MENU_ITEM_COUNT = 2;
    static final int SECTION_MENU_OFFSET_X = 10;
    static final int SECTION_MENU_OFFSET_Y = 10;
    static final String MENU_CHECK_MARK = "\u2714";
    static final int MENU_TITLE_COLOR = 0xFFFFFFFF;
    static final int MENU_OPTION_COLOR = 0xFFfb8f13;
    static final int MENU_OPTION_COLOR_UNSELECTED = 0xFF808080;
    static final String ADVANCED_MARK = " MkII";
    static final float OWNER_NAME_SCALE = 0.5F;
    final Player player;
    TerminalScreenLayout.Variant variant = TerminalScreenLayout.SMALL;
    EditBox searchBar;
    EditBox titleEditBox;
    int titleBoxHeight;
    int editingSection = -1;
    String editingBackupName = "";
    final Map<Integer, TitleScrollAnimation> titleScrollAnimations = new HashMap<>();
    int lastTitleClickSection = -1;
    long lastTitleClickTime;
    double lastTitleClickX;
    double lastTitleClickY;
    TerminalViewPayload view = new TerminalViewPayload(false, 0, 0, List.of(), List.of(), List.of());
    List<ClientLayoutEntry> cachedLayoutEntries = null;
    int cachedLayoutRevision = -1;
    int layoutRevision = 0;
    final Long2ObjectOpenHashMap<ItemStack> remoteItems = new Long2ObjectOpenHashMap<>();
    final Long2IntOpenHashMap remoteSlotLimits = new Long2IntOpenHashMap();
    final Long2ObjectOpenHashMap<UUID> remoteConnectionIds = new Long2ObjectOpenHashMap<>();
    final Long2IntOpenHashMap remoteStorageSlots = new Long2IntOpenHashMap();
    RemoteHit hoveredRemote;
    boolean hoveredUnavailableIcon;
    boolean hoveredNoticeDismiss;
    int hoveredOrganizeSection = -1;
    int hoveredFilterSection = -1;
    boolean sectionMenuOpen;
    int sectionMenuSourceButton = SECTION_BUTTON_NONE;
    int sectionMenuSourceSection = -1;
    final Map<Integer, Integer> sectionSelectedOrganize = new HashMap<>();
    final Set<Integer> filterEditSections = new HashSet<>();
    final Map<Integer, List<ItemStack>> filterEditItems = new HashMap<>();
    final Map<Integer, Integer> filterSectionMode = new HashMap<>();
    int sectionMenuX;
    int sectionMenuY;
    final ClientTooltipPositioner sectionMenuPositioner = new ClientTooltipPositioner() {
        @Override
        public Vector2i positionTooltip(int guiLeft, int guiTop, int mouseX, int mouseY, int width, int height) {
            int x = Math.max(4, Math.min(sectionMenuX, guiLeft - width - 4));
            int y = Math.max(4, Math.min(sectionMenuY, guiTop - height - 4));
            return new Vector2i(x, y);
        }
    }
    ;
    boolean draggingScroller;
    final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets = new ArrayList<>();
    final Long2ObjectOpenHashMap<ItemStack> remotePreviewItems = new Long2ObjectOpenHashMap<>();
    final Int2ObjectOpenHashMap<ItemStack> playerPreviewItems = new Int2ObjectOpenHashMap<>();
    ItemStack remotePreviewCarried;
    ItemStack remoteDragInitialCarried = ItemStack.EMPTY;
    boolean remoteDragShift;
    int remoteDragMode;
    int itemDragButton = -1;
    boolean itemDragShift;
    boolean itemDragMoved;
    boolean itemDragCreative;
    int itemDragStartSlot = -1;
    final Set<Integer> itemDragSlots = new LinkedHashSet<>();
    long nextOperationSequence;
    long pendingOperationSequence;
    long lastAppliedOperationSequence;
    long nextShiftPreviewRequestId;
    long latestShiftPreviewRequestId;
    long appliedShiftPreviewRequestId;
    boolean shiftDragCommitPending;
    final Int2ObjectOpenHashMap<ItemStack> visualPlayerPreviewItems = new Int2ObjectOpenHashMap<>();
    final Long2ObjectOpenHashMap<ItemStack> visualRemotePreviewItems = new Long2ObjectOpenHashMap<>();
    ItemStack visualRemotePreviewCarried;
    public StorageManagerGUIScreen(StorageManagerGUIMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        player = inventory.player;
        imageWidth = TerminalScreenLayout.SMALL.imageWidth();
        imageHeight = TerminalScreenLayout.SMALL.imageHeight();
    }
    int remoteSlotLimit(long slotKey, ItemStack stack) {
        return remoteSlotLimits.getOrDefault(slotKey, stack.getMaxStackSize());
    }

    private int measureTitleWidth(String text) {
        return ScreenTitleEditing.measureTitleWidth(this, text);
    }

    private double animatedTitleOffset(int sectionIndex, int maxScroll) {
        return ScreenTitleEditing.animatedTitleOffset(this, sectionIndex, maxScroll);
    }

    private void drawClippedTitle(GuiGraphics graphics, Component label, int titleX, int titleY, double offset) {
        ScreenTitleEditing.drawClippedTitle(this, graphics, label, titleX, titleY, offset);
    }

    private void updateTitleEditBoxRect(int sectionIndex) {
        ScreenTitleEditing.updateTitleEditBoxRect(this, sectionIndex);
    }

    private void startTitleEdit(int sectionIndex) {
        ScreenTitleEditing.startTitleEdit(this, sectionIndex);
    }

    private void confirmTitleEdit() {
        ScreenTitleEditing.confirmTitleEdit(this);
    }

    private void cancelTitleEdit() {
        ScreenTitleEditing.cancelTitleEdit(this);
    }

    private void setSectionLabel(int sectionIndex, Component label) {
        ScreenViewState.setSectionLabel(this, sectionIndex, label);
    }

    private int titleSectionAt(double mouseX, double mouseY) {
        return ScreenTitleEditing.titleSectionAt(this, mouseX, mouseY);
    }

    private void handleTitleClick(int sectionIndex, double mouseX, double mouseY, int button) {
        ScreenTitleEditing.handleTitleClick(this, sectionIndex, mouseX, mouseY, button);
    }

    private int[] sectionButtonRects(int top) {
        return ScreenSectionMenus.sectionButtonRects(this, top);
    }

    private SectionButtonHit sectionButtonHit(double mouseX, double mouseY) {
        return ScreenSectionMenus.sectionButtonHit(this, mouseX, mouseY);
    }

    record SectionButtonHit(int section, int kind) { }

    private void handleSectionButtonClick(int button) {
        ScreenSectionMenus.handleSectionButtonClick(this, button);
    }

    private void openSectionMenu(int sourceButton, int sourceSection, double mouseX, double mouseY) {
        ScreenSectionMenus.openSectionMenu(this, sourceButton, sourceSection, mouseX, mouseY);
    }

    private void closeSectionMenu() {
        ScreenSectionMenus.closeSectionMenu(this);
    }

    private void toggleFilterEditMode(int section) {
        ScreenSectionMenus.toggleFilterEditMode(this, section);
    }

    private void startFilterEdit(int section) {
        ScreenSectionMenus.startFilterEdit(this, section);
    }

    private void saveFilter(int section) {
        ScreenSectionMenus.saveFilter(this, section);
    }

    private static boolean filterListsEqual(List<ItemStack> a, List<ItemStack> b) {
        return ScreenSectionMenus.filterListsEqual(null, a, b);
    }

    private void handleFilterSlotClick(int section, int slot, int button) {
        ScreenSectionMenus.handleFilterSlotClick(this, section, slot, button);
    }

    private void clearFilterSlot(int section, int slot) {
        ScreenSectionMenus.clearFilterSlot(this, section, slot);
    }

    private boolean isFilterEditing(int section) {
        return ScreenSectionMenus.isFilterEditing(this, section);
    }

    private ItemStack filterSlotStack(int section, int slot) {
        return ScreenSectionMenus.filterSlotStack(this, section, slot);
    }

    private void selectSectionMenuOption(int sourceButton, int option) {
        ScreenSectionMenus.selectSectionMenuOption(this, sourceButton, option);
    }

    private int sectionMenuSelectedOrganizeFor(int section) {
        return ScreenSectionMenus.sectionMenuSelectedOrganizeFor(this, section);
    }

    private int sectionMenuSelectedFor(int sourceButton) {
        return ScreenSectionMenus.sectionMenuSelectedFor(this, sourceButton);
    }

    private int sectionMenuLineCount(int sourceButton) {
        return ScreenSectionMenus.sectionMenuLineCount(this, sourceButton);
    }

    private boolean sectionMenuLineSelectable(int sourceButton, int line) {
        return ScreenSectionMenus.sectionMenuLineSelectable(this, sourceButton, line);
    }

    private MutableComponent sectionMenuLine(int sourceButton, int line) {
        return ScreenSectionMenus.sectionMenuLine(this, sourceButton, line);
    }

    private String sectionMenuTranslationKey(int sourceButton, int option) {
        return ScreenSectionMenus.sectionMenuTranslationKey(this, sourceButton, option);
    }

    private int sectionMenuOptionAt(double mouseX, double mouseY, int sourceButton) {
        return ScreenSectionMenus.sectionMenuOptionAt(this, mouseX, mouseY, sourceButton);
    }

    private void renderSectionMenu(GuiGraphics graphics, int mouseX, int mouseY, int sourceButton) {
        ScreenSectionMenus.renderSectionMenu(this, graphics, mouseX, mouseY, sourceButton);
    }

    private boolean handleSectionMenuClick(double mouseX, double mouseY, int button, int sourceButton) {
        return ScreenSectionMenus.handleSectionMenuClick(this, mouseX, mouseY, button, sourceButton);
    }

    @Override
    protected void init() {
        int configuredScale = Minecraft.getInstance().options.guiScale().get();
        boolean useBig = TerminalScaleChoice.useBig(configuredScale);
        variant = useBig ? TerminalScreenLayout.BIG : TerminalScreenLayout.SMALL;
        imageWidth = variant.imageWidth();
        imageHeight = variant.imageHeight();
        titleLabelX = variant.mainArea().left();
        super.init();
        searchBar = new EditBox(font, leftPos + variant.searchArea().left(), topPos + variant.searchArea().top(),
                variant.searchArea().width(), variant.searchArea().height(),
                Component.translatable("gui.simplestoragemanager.storage_manager_gui.search_bar"));
        searchBar.setBordered(false);
        searchBar.setTextColor(0xFFFFFF);
        searchBar.setTextColorUneditable(0xFFFFFF);
        searchBar.setMaxLength(256);
        searchBar.setResponder(ignored -> requestView(0));
        addRenderableWidget(searchBar);
        titleBoxHeight = font.lineHeight + 2;
        titleEditBox = new EditBox(font, 0, 0, TerminalScreenLayout.TITLE_BOX_WIDTH, titleBoxHeight, Component.empty());
        titleEditBox.setBordered(false);
        titleEditBox.setTextColor(0xFFFFFF);
        titleEditBox.setTextColorUneditable(0xFFFFFF);
        titleEditBox.setMaxLength(256);
        titleEditBox.setResponder(ignored -> { });
        titleEditBox.setVisible(false);
        addRenderableWidget(titleEditBox);
        requestView(0);
    }
    void requestView(int scroll) {
        int clamped = Math.max(0, Math.min(view.maxScroll(), scroll));
        PacketDistributor.sendToServer(new TerminalViewRequestPayload(searchBar == null ? "" : searchBar.getValue(),
                clamped, variant == TerminalScreenLayout.BIG));
    }

    public void applyView(TerminalViewPayload payload) {
        ScreenViewState.applyView(this, payload);
    }

    private void applyOriginSlotLimits(TerminalViewPayload payload) {
        ScreenViewState.applyOriginSlotLimits(this, payload);
    }

    public void applyConnectionStatus(TerminalConnectionStatusPayload payload) {
        ScreenViewState.applyConnectionStatus(this, payload);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ScreenRemoteRendering.renderBg(this, graphics, partialTick, mouseX, mouseY);
    }

    private void renderPlayer(GuiGraphics graphics, int mouseX, int mouseY) {
        ScreenRemoteRendering.renderPlayer(this, graphics, mouseX, mouseY);
    }

    private void drawRemoteSections(GuiGraphics graphics, int mouseX, int mouseY) {
        ScreenRemoteRendering.drawRemoteSections(this, graphics, mouseX, mouseY);
    }

    private void drawUnavailable(GuiGraphics graphics, TerminalViewPayload.Section section,
                                 int left, int top, int right, int bottom, int mouseX, int mouseY) {
        ScreenRemoteRendering.drawUnavailable(this, graphics, section, left, top, right, bottom, mouseX, mouseY);
    }

    private void drawReplacementNotice(GuiGraphics graphics, TerminalViewPayload.Notice notice,
                                       int left, int top, int right, int bottom, int mouseX, int mouseY) {
        ScreenRemoteRendering.drawReplacementNotice(this, graphics, notice, left, top, right, bottom, mouseX, mouseY);
    }

    private void renderStaticItems(GuiGraphics graphics) {
        ScreenRemoteRendering.renderStaticItems(this, graphics);
    }

    private void renderCrafting(GuiGraphics graphics) {
        ScreenRemoteRendering.renderCrafting(this, graphics);
    }

    private void renderSlotItem(GuiGraphics graphics, Slot slot, TerminalScreenLayout.Point point) {
        ScreenRemoteRendering.renderSlotItem(this, graphics, slot, point);
    }

    private void renderItemDecorations(GuiGraphics graphics, ItemStack stack, int x, int y) {
        ScreenRemoteRendering.renderItemDecorations(this, graphics, stack, x, y);
    }

    private void drawDottedFrame(GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        ScreenRemoteRendering.drawDottedFrame(this, graphics, left, top, right, bottom, color);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        ScreenRemoteRendering.renderLabels(this, graphics, mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
    }
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        ItemStack carried = menu.getCarried();
        if (visualRemotePreviewCarried != null) menu.setCarried(visualRemotePreviewCarried.copy());
        if (editingSection >= 0 && titleEditBox != null) {
            updateTitleEditBoxRect(editingSection);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        if (visualRemotePreviewCarried != null) menu.setCarried(carried);
        if (sectionMenuOpen) {
            renderSectionMenu(graphics, mouseX, mouseY, sectionMenuSourceButton);
        }
        if (!sectionMenuOpen && isPointInside(variant.cross(), TerminalScreenLayout.BUTTON_SIZE, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.simplestoragemanager.storage_manager_gui.clear_crafting"),
                    mouseX, mouseY);
        } else if (isPointInside(variant.lockButton(), TerminalScreenLayout.LOCK_BUTTON_SIZE, mouseX, mouseY)) {
            List<net.minecraft.util.FormattedCharSequence> lines = new ArrayList<>();
            String stateKey = view.locked() ? "screen.simplestoragemanager.inventory_lock.disable"
                    : "screen.simplestoragemanager.inventory_lock.enable";
            lines.addAll(font.split(Component.translatable(stateKey).withStyle(ChatFormatting.WHITE), 180));
            if (hasShiftDown()) {
                String descriptionKey = view.locked() ? "screen.simplestoragemanager.inventory_lock.disabled_description"
                        : "screen.simplestoragemanager.inventory_lock.enabled_description";
                lines.addAll(font.split(Component.translatable(descriptionKey).withStyle(ChatFormatting.GRAY), 180));
            } else {
                lines.addAll(font.split(Component.translatable("screen.simplestoragemanager.inventory_lock.shift_hint")
                        .withStyle(ChatFormatting.GRAY), 180));
            }
            graphics.renderTooltip(font, lines, mouseX, mouseY);
        } else if (!sectionMenuOpen && hoveredOrganizeSection >= 0 && view.advanced()) {
            graphics.renderTooltip(font,
                    Component.translatable("gui.simplestoragemanager.storage_manager_gui.organize_inventory"),
                    mouseX, mouseY);
        } else if (!sectionMenuOpen && hoveredFilterSection >= 0 && view.advanced()) {
            if (isFilterEditing(hoveredFilterSection)) {
                graphics.renderTooltip(font,
                        Component.translatable("gui.simplestoragemanager.storage_manager_gui.close_inventory_filter"),
                        mouseX, mouseY);
            } else {
                graphics.renderTooltip(font,
                        Component.translatable("gui.simplestoragemanager.storage_manager_gui.open_inventory_filter"),
                        mouseX, mouseY);
            }
        } else if (hoveredNoticeDismiss) {
            graphics.renderTooltip(font, Component.translatable("screen.simplestoragemanager.dismiss_notice"),
                    mouseX, mouseY);
        } else if (hoveredUnavailableIcon) {
            List<net.minecraft.util.FormattedCharSequence> lines = font.split(
                    Component.translatable("screen.simplestoragemanager.unavailable_tooltip"), 180);
            graphics.renderTooltip(font, lines, mouseX, mouseY);
        } else if (hoveredRemote != null && !hoveredRemote.stack().isEmpty()) {
            graphics.renderTooltip(font, hoveredRemote.stack(), mouseX, mouseY);
        } else {
            Slot hoveredSlot = staticSlotAt(mouseX, mouseY);
            if (hoveredSlot != null && !hoveredSlot.getItem().isEmpty()) {
                graphics.renderTooltip(font, hoveredSlot.getItem(), mouseX, mouseY);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Boolean handled = ScreenInputHandling.mouseClicked(this, mouseX, mouseY, button);
        return handled != null ? handled : super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean isCreativePickButton(int button) {
        return ScreenInputHandling.isCreativePickButton(this, button);
    }

    private boolean isManualDragStartAllowed(ItemStack carried, boolean startInOriginInventory, boolean startInPlayerInventory) {
        return ScreenDragPreview.isManualDragStartAllowed(this, carried, startInOriginInventory, startInPlayerInventory);
    }

    private boolean isPlayerInventoryDragStartSlot(int slotIndex) {
        return ScreenDragPreview.isPlayerInventoryDragStartSlot(this, slotIndex);
    }

    private boolean isCraftingDragStartSlot(int slotIndex) {
        return ScreenDragPreview.isCraftingDragStartSlot(this, slotIndex);
    }

    private boolean isRemoteDragStartInOrigin(RemoteHit hit) {
        return ScreenDragPreview.isRemoteDragStartInOrigin(this, hit);
    }

    private void clearItemDragState() {
        ScreenDragPreview.clearItemDragState(this);
    }

    private void beginRemoteDrag(RemoteHit hit, int button, boolean shift, boolean creative) {
        ScreenDragPreview.beginRemoteDrag(this, hit, button, shift, creative);
    }

    private void beginStaticDrag(Slot slot, int button, boolean shift, boolean creative) {
        ScreenDragPreview.beginStaticDrag(this, slot, button, shift, creative);
    }

    private void addStaticDragTarget(Slot slot) {
        ScreenDragPreview.addStaticDragTarget(this, slot);
    }

    private void updateCombinedPreview() {
        ScreenDragPreview.updateCombinedPreview(this);
    }

    private void updateStaticPreview() {
        ScreenDragPreview.updateStaticPreview(this);
    }

    private void updateShiftPreview() {
        ScreenDragPreview.updateShiftPreview(this);
    }

    private boolean isUpgradeExtractionShiftDrag() {
        return ScreenDragPreview.isUpgradeExtractionShiftDrag(this);
    }

    private void updateUpgradeExtractionPreview() {
        ScreenDragPreview.updateUpgradeExtractionPreview(this);
    }

    public void applyShiftDragPreview(TerminalShiftDragPreviewPayload payload) {
        ScreenDragPreview.applyShiftDragPreview(this, payload);
    }

    private void finishItemDrag() {
        ScreenDragPreview.finishItemDrag(this);
    }

    private void sendShiftDragCommit() {
        ScreenDragPreview.sendShiftDragCommit(this);
    }

    private void cancelPendingShiftDrag() {
        ScreenDragPreview.cancelPendingShiftDrag(this);
    }

    private void addRemoteDragTarget(RemoteHit hit) {
        ScreenDragPreview.addRemoteDragTarget(this, hit);
    }

    private void finishDragWhenCarriedIsEmpty() {
        ScreenDragPreview.finishDragWhenCarriedIsEmpty(this);
    }

    private int eligibleDragSlotCount() {
        return ScreenDragPreview.eligibleDragSlotCount(this);
    }

    private void updateRemotePreview() {
        ScreenDragPreview.updateRemotePreview(this);
    }

    private void insertPreviewIntoPlayerInventory(ItemStack moving) {
        ScreenDragPreview.insertPreviewIntoPlayerInventory(this, moving);
    }

    private void clearRemotePreview() {
        ScreenDragPreview.clearRemotePreview(this);
    }

    private void publishVisualPreview() {
        ScreenDragPreview.publishVisualPreview(this);
    }

    private void clearVisualPreview() {
        ScreenDragPreview.clearVisualPreview(this);
    }

    private RemoteHit remoteHitAt(double mouseX, double mouseY) {
        return ScreenHover.remoteHitAt(this, mouseX, mouseY);
    }

    private boolean clickNotice(double mouseX, double mouseY) {
        return ScreenHover.clickNotice(this, mouseX, mouseY);
    }

    private Slot staticSlotAt(double mouseX, double mouseY) {
        return ScreenHover.staticSlotAt(this, mouseX, mouseY);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        Boolean handled = ScreenInputHandling.mouseDragged(this, mouseX, mouseY, button, dragX, dragY);
        return handled != null ? handled : super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        Boolean handled = ScreenInputHandling.mouseReleased(this, mouseX, mouseY, button);
        return handled != null ? handled : super.mouseReleased(mouseX, mouseY, button);
    }

    private void updateScroll(double mouseY) {
        ScreenInputHandling.updateScroll(this, mouseY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        Boolean handled = ScreenInputHandling.mouseScrolled(this, mouseX, mouseY, scrollX, scrollY);
        return handled != null ? handled : super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        Boolean handled = ScreenInputHandling.keyPressed(this, keyCode, scanCode, modifiers);
        return handled != null ? handled : super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        Boolean handled = ScreenInputHandling.charTyped(this, codePoint, modifiers);
        return handled != null ? handled : super.charTyped(codePoint, modifiers);
    }

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        String value = searchBar == null ? "" : searchBar.getValue();
        super.resize(minecraft, width, height);
        if (editingSection >= 0) cancelTitleEdit();
        if (searchBar != null) searchBar.setValue(value);
    }
    @Override
    public void updateMenuState(int elementType, String name, Object state) { }
    boolean isInside(TerminalScreenLayout.Rect rect, double mouseX, double mouseY) {
        return mouseX >= leftPos + rect.left() && mouseX < leftPos + rect.right() + 1
                && mouseY >= topPos + rect.top() && mouseY < topPos + rect.bottom() + 1;
    }

    public Slot getSlotAtRelative(double x, double y) {
        return ScreenHover.getSlotAtRelative(this, x, y);
    }

    public ItemStack getHoveredItem(double mouseX, double mouseY) {
        return TerminalHoverHit.hovered(hoverContext(), mouseX, mouseY).stack();
    }

    public Rect2i getHoveredSlotRect(double mouseX, double mouseY) {
        return ScreenHover.getHoveredSlotRect(this, mouseX, mouseY);
    }

    private TerminalHoverHit.Context hoverContext() {
        return ScreenHover.hoverContext(this);
    }

    boolean pointHit(TerminalScreenLayout.Point point, double x, double y) {
        return x >= point.x() && x < point.x() + 18 && y >= point.y() && y < point.y() + 18;
    }
    boolean isPointInside(TerminalScreenLayout.Point point, int size, double mouseX, double mouseY) {
        return mouseX >= leftPos + point.x() && mouseX < leftPos + point.x() + size
                && mouseY >= topPos + point.y() && mouseY < topPos + point.y() + size;
    }
    long key(int section, int slot) { return ((long) section << 32) | (slot & 0xFFFFFFFFL); }

    int sectionHeight(int slotCount) {
        int rows = Math.max(1, (slotCount + 8) / 9);
        return 12 + rows * SLOT_SIZE + 2 + 4;
    }
    static final class TitleScrollAnimation {
        long startedAtTick = -1L;
    }
    record RemoteHit(int section, int slot, ItemStack stack) { }
    record ClientLayoutEntry(int sectionIndex, TerminalViewPayload.Section section,
                                     TerminalViewPayload.Notice notice) {
        static ClientLayoutEntry section(int index, TerminalViewPayload.Section section) {
            return new ClientLayoutEntry(index, section, null);
        }

        static ClientLayoutEntry notice(TerminalViewPayload.Notice notice) {
            return new ClientLayoutEntry(-1, null, notice);
        }
    }

    // Accessors used by the package-private helper classes.
    final net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu() { return menu; }
    final net.minecraft.client.gui.Font font() { return font; }
    final net.minecraft.client.Minecraft mc() { return minecraft; }
    final int left() { return leftPos; }
    final int top() { return topPos; }
    final int titleX() { return titleLabelX; }
    final int titleY() { return titleLabelY; }
    final int imageW() { return imageWidth; }
    final int imageH() { return imageHeight; }
    final net.minecraft.network.chat.Component titleComp() { return title; }
}
