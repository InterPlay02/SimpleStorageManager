package net.interplay.simplestoragemanager.world.inventory;

import net.minecraft.server.players.NameAndId;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
// 1.21.8: Equipable moved to net.minecraft.world.item.equipment and is now a data component.
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundSource;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.interplay.simplestoragemanager.access.InventoryAccess;
import net.interplay.simplestoragemanager.access.AccessRule;
import net.interplay.simplestoragemanager.config.SimplestoragemanagerConfig;
import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.access.InventoryAdapter;
import net.interplay.simplestoragemanager.access.MultiblockDiscovery;
import net.interplay.simplestoragemanager.data.TerminalConnection;
import net.interplay.simplestoragemanager.data.TerminalDataComponents;
import net.interplay.simplestoragemanager.item.inventory.StorageManagerInventoryCapability;
import net.interplay.simplestoragemanager.logic.InventoryFilterLogic;
import net.interplay.simplestoragemanager.logic.InventoryOrganizerLogic;
import net.interplay.simplestoragemanager.logic.StorageSearch;
import net.interplay.simplestoragemanager.logic.TerminalInsertionRules;
import net.interplay.simplestoragemanager.logic.ShiftDragInsertionRules;
import net.interplay.simplestoragemanager.logic.ShiftDragPlanner;
import net.interplay.simplestoragemanager.logic.ManualInsertionRules;
import net.interplay.simplestoragemanager.logic.ManualExtractionRules;
import net.interplay.simplestoragemanager.logic.UpgradeSlotRules;
import net.interplay.simplestoragemanager.logic.UpgradeAccessRules;
import net.interplay.simplestoragemanager.logic.TerminalOwnershipRules;
import net.interplay.simplestoragemanager.network.TerminalNoticeDismissPayload;
import net.interplay.simplestoragemanager.network.TerminalRenamePayload;
import net.interplay.simplestoragemanager.network.TerminalStorageClickPayload;
import net.interplay.simplestoragemanager.network.TerminalConnectionStatusPayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;
import net.interplay.simplestoragemanager.network.TerminalViewRequestPayload;
import net.interplay.simplestoragemanager.network.TerminalFilterSavePayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewPayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewRequestPayload;
import net.interplay.simplestoragemanager.world.TerminalSavedData;
import net.interplay.simplestoragemanager.world.TerminalOriginMemory;
import net.interplay.simplestoragemanager.integration.StorageDrawersManualClicks;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.interplay.simplestoragemanager.entity.PinnedTerminalEntity;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModMenus;
import net.interplay.simplestoragemanager.client.gui.TerminalScreenLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Menu for the terminal. Remote inventories are data snapshots, never menu slots. */
public class StorageManagerGUIMenu extends AbstractContainerMenu implements SimplestoragemanagerModMenus.MenuAccessor {
    static final int SECTION_LABEL_HEIGHT = 12;
    static final int SECTION_GAP = 4;
    static final int SLOT_SIZE = 18;
    static final int PLAYER_DESTINATION_SECTION = -1;

    /** Index of the first of the 9 terminal crafting-grid slots. */
    public static final int CRAFTING_GRID_START = 45;
    /** Number of terminal crafting-grid slots. */
    public static final int CRAFTING_GRID_COUNT = 9;
    /** Index of the first player main-inventory slot (main inventory + hotbar follow contiguously). */
    public static final int PLAYER_INVENTORY_START = 8;
    /** Number of player inventory slots tracked by recipe viewers (27 main + 9 hotbar). */
    public static final int PLAYER_INVENTORY_COUNT = 36;

    public final Map<String, Object> menuState = new HashMap<>();
    public final Level world;
    public final Player entity;
    public final InteractionHand hand;
    private final PinnedTerminalEntity pinnedEntity;
    public final int upgradeStart;
    public final int armorStart;
    public final int offhandIndex;
    public final int mainInventoryStart;
    public final int hotbarStart;
    public final int craftingResultIndex;
    public final int craftingGridStart;

    final Map<Integer, Slot> customSlots = new HashMap<>();
    final Container visualContainer = new SimpleContainer(1);
    final CraftingContainer craftingGrid;
    final ResultContainer craftingResult = new ResultContainer();
    UUID terminalId;
    String search = "";
    int scrollOffset;
    boolean big;
    boolean closed;
    int passiveCheckTicks;
    long lastOperationSequence;
    long appliedOperationSequence;
    long latestShiftDragPreviewRequestId;
    ShiftDragSnapshot latestShiftDragPreviewSnapshot;
    List<ServerSection> serverSections = List.of();
    Map<TerminalConnection, ConnectionStatus> connectionStatuses = new HashMap<>();
    TerminalViewPayload view = new TerminalViewPayload(false, 0, 0, List.of(), List.of(), List.of());

    // 1.21.8 removed the extraData buffer from menu opening; MenuType creates menus with (id, inventory).
    public StorageManagerGUIMenu(int id, Inventory inventory) {
        this(id, inventory, inferHand(inventory));
    }

    public StorageManagerGUIMenu(int id, Inventory inventory, SimplestoragemanagerModMenus.MenuOpenData data) {
        this(id, inventory, data.hand() == 1 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND,
                resolvePinnedEntity(inventory, data.pinnedEntityId()));
    }

    private static PinnedTerminalEntity resolvePinnedEntity(Inventory inventory, int entityId) {
        if (entityId < 0) return null;
        net.minecraft.world.entity.Entity found = inventory.player.level().getEntity(entityId);
        return found instanceof PinnedTerminalEntity pinned ? pinned : null;
    }

    /** Legacy payload constructors remain for integrations built against the old hand-only menu. */
    public StorageManagerGUIMenu(int id, Inventory inventory, Byte hand) {
        this(id, inventory, hand != null && hand == 1 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
    }

    public StorageManagerGUIMenu(int id, Inventory inventory, FriendlyByteBuf extraData) {
        this(id, inventory, readHand(extraData));
    }

    /** Fallback on the client, which no longer receives the hand byte: the held terminal identifies it. */
    static InteractionHand inferHand(Inventory inventory) {
        Player player = inventory.player;
        boolean mainHeld = player.getItemInHand(InteractionHand.MAIN_HAND)
                .is(SimplestoragemanagerModItems.STORAGE_MANAGER);
        boolean offHeld = player.getItemInHand(InteractionHand.OFF_HAND)
                .is(SimplestoragemanagerModItems.STORAGE_MANAGER);
        return offHeld && !mainHeld ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    public StorageManagerGUIMenu(int id, Inventory inventory, InteractionHand hand) {
        this(id, inventory, hand, null);
    }

    public StorageManagerGUIMenu(int id, Inventory inventory, InteractionHand hand, PinnedTerminalEntity pinnedEntity) {
        super(SimplestoragemanagerModMenus.STORAGE_MANAGER_GUI, id);
        this.entity = inventory.player;
        this.world = entity.level();
        this.hand = hand;
        this.pinnedEntity = pinnedEntity;
        if (!world.isClientSide()) {
            terminalId = terminalId();
            refreshServerView();
        }

        upgradeStart = slots.size();
        for (int i = 0; i < 3; i++) {
            Slot slot = new TerminalUpgradeSlot(this, i);
            addSlot(slot);
            customSlots.put(slot.index, slot);
        }

        armorStart = slots.size();
        addGuiSlot(new PlayerArmorGuiSlot(this, inventory, 39, 0, 0, EquipmentSlot.HEAD));
        addGuiSlot(new PlayerArmorGuiSlot(this, inventory, 38, 0, 0, EquipmentSlot.CHEST));
        addGuiSlot(new PlayerArmorGuiSlot(this, inventory, 37, 0, 0, EquipmentSlot.LEGS));
        addGuiSlot(new PlayerArmorGuiSlot(this, inventory, 36, 0, 0, EquipmentSlot.FEET));
        offhandIndex = slots.size();
        addGuiSlot(new GuiSlot(this, inventory, 40, 0, 0));

        mainInventoryStart = slots.size();
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addGuiSlot(new GuiSlot(this, inventory, column + (row + 1) * 9, 0, 0));
            }
        }
        hotbarStart = slots.size();
        for (int column = 0; column < 9; column++) {
            addGuiSlot(new GuiSlot(this, inventory, column, 0, 0));
        }

        craftingGrid = new TransientCraftingContainer(this, 3, 3);
        craftingResultIndex = slots.size();
        Slot resultSlot = new ResultSlot(entity, craftingGrid, craftingResult, 0, 0, 0) {
            @Override
            public boolean isActive() {
                return !world.isClientSide();
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                // Normal crafting clicks take the crafted stack here. Shift-clicks call this with
                // EMPTY after the output was already inserted, so they are handled in
                // MenuCraftingLogic.quickMoveCraftingResult instead.
                handleCopiedTerminal(stack);
                super.onTake(player, stack);
            }
        };
        addSlot(resultSlot);
        customSlots.put(resultSlot.index, resultSlot);
        craftingGridStart = slots.size();
        for (int i = 0; i < 9; i++) {
            addGuiSlot(new GuiSlot(this, craftingGrid, i, 0, 0));
        }
    }

    void addGuiSlot(Slot slot) {
        addSlot(slot);
        customSlots.put(slot.index, slot);
    }

    static InteractionHand readHand(FriendlyByteBuf buffer) {
        return buffer != null && buffer.readableBytes() > 0 && buffer.readByte() == 1
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    public ItemStack terminalStack() {
        ItemStack stack = pinnedEntity == null ? entity.getItemInHand(hand) : pinnedEntity.getPinnedStack();
        return stack.is(SimplestoragemanagerModItems.STORAGE_MANAGER) ? stack : ItemStack.EMPTY;
    }

    /**
     * Completes a copy recipe: duplicates the source's saved data under the new terminal id and
     * strips the temporary marker before the item is handed to the player. Safe to call twice.
     */
    void handleCopiedTerminal(ItemStack stack) {
        if (stack == null || stack.isEmpty() || world.isClientSide()) return;
        UUID sourceId = stack.get(TerminalDataComponents.COPY_SOURCE_ID);
        if (sourceId == null) return;
        UUID newId = stack.get(TerminalDataComponents.TERMINAL_ID);
        if (newId != null && entity instanceof ServerPlayer serverPlayer) {
            TerminalSavedData.get(serverPlayer.level()).copyTerminalData(sourceId, newId);
        }
        stack.remove(TerminalDataComponents.COPY_SOURCE_ID);
    }

    public boolean isPlayerInventorySlot(int index) {
        return index >= mainInventoryStart && index < hotbarStart + 9;
    }

    public boolean isOutsidePlayerInventorySlot(int index) {
        return index >= upgradeStart && index < upgradeStart + 3
                || index >= armorStart && index <= offhandIndex
                || index >= craftingGridStart && index < craftingGridStart + 9;
    }

    boolean isShiftDragExtractionPreviewSlot(int index) {
        return index >= upgradeStart && index < upgradeStart + 3
                || index >= armorStart && index < armorStart + 4
                || index >= craftingGridStart && index < craftingGridStart + 9;
    }

    public UUID terminalId() {
        ItemStack stack = terminalStack();
        if (stack.isEmpty()) return null;
        UUID id = stack.get(TerminalDataComponents.TERMINAL_ID);
        if (id == null && !world.isClientSide()) {
            id = UUID.randomUUID();
            stack.set(TerminalDataComponents.TERMINAL_ID, id);
            if (pinnedEntity != null) pinnedEntity.setPinnedStack(stack);
            else entity.getInventory().setChanged();
        }
        // Complete a copy whose result was taken from a vanilla crafting menu (which never
        // calls handleCopiedTerminal): copy the source data once, on first open.
        if (!world.isClientSide() && id != null && stack.get(TerminalDataComponents.COPY_SOURCE_ID) != null) {
            handleCopiedTerminal(stack);
            if (pinnedEntity != null) pinnedEntity.setPinnedStack(stack);
            else entity.getInventory().setChanged();
        }
        terminalId = id;
        return id;
    }

    public boolean isTerminalSlot(int slotId) {
        if (pinnedEntity != null) return false;
        if (hand == InteractionHand.OFF_HAND) return slotId == offhandIndex;
        // 1.21.8: Inventory.selected is private; getSelectedSlot() is the accessor.
        return slotId == hotbarStart + entity.getInventory().getSelectedSlot();
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (isTerminalSlot(slotId)) return;
        if (slotId >= armorStart && slotId < armorStart + 4) {
            ItemStack previousArmor = slots.get(slotId).getItem().copy();
            super.clicked(slotId, button, clickType, player);
            ItemStack equipped = slots.get(slotId).getItem();
            if (!world.isClientSide() && !equipped.isEmpty() && !ItemStack.matches(previousArmor, equipped)) {
                playArmorEquipSound(player, equipped);
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    void playArmorEquipSound(Player player, ItemStack equipped) {
        // 1.21.8: read Equippable from the stack component; equipSound() replaces getEquipSound().
        Equippable equipable = equipped.get(DataComponents.EQUIPPABLE);
        if (equipable != null && player instanceof ServerPlayer serverPlayer) {
            // 1.21.11: Player.playNotifySound was removed and player.playSound(...)
            // does not reach the equipping player, so send the sound packet directly.
            serverPlayer.connection.send(new ClientboundSoundPacket(equipable.equipSound(),
                    SoundSource.PLAYERS, player.getX(), player.getY(), player.getZ(),
                    1.0F, 1.0F, player.getRandom().nextLong()));
        }
    }

    public void clearCraftingGrid(ServerPlayer player) {
        if (world.isClientSide() || !stillValid(player)) return;
        returnCraftingItems(player, false);
        broadcastChanges();
        broadcastFullState();
        refreshServerView();
    }

    public void toggleInventoryLock(ServerPlayer player) {
        if (world.isClientSide() || !stillValid(player) || !canUseConnectedInventories(player, true)) return;
        UUID id = terminalId();
        if (id == null) return;
        // 1.21.8: ServerPlayer.serverLevel() was removed; level() is already a ServerLevel here.
        TerminalSavedData data = TerminalSavedData.get(player.level());
        boolean locked = !data.isLocked(id);
        data.setLocked(id, locked);
        if (!locked) TerminalOriginMemory.clearTerminal(player, id);
        refreshServerView();
    }

    public TerminalViewPayload view() { return view; }

    public void applyView(TerminalViewPayload payload) {
        if (world.isClientSide() && payload.operationSequence() < appliedOperationSequence) return;
        if (world.isClientSide()) appliedOperationSequence = payload.operationSequence();
        view = payload;
        if (world.isClientSide()) {
            big = payload.big();
            scrollOffset = payload.scrollOffset();
        }
    }

    public void applyConnectionStatus(int sectionIndex, int status, Component label) {
        if (sectionIndex < 0 || sectionIndex >= view.sections().size()) return;
        List<TerminalViewPayload.Section> sections = new ArrayList<>(view.sections());
        TerminalViewPayload.Section current = sections.get(sectionIndex);
        sections.set(sectionIndex, new TerminalViewPayload.Section(label, current.coordinate(), status,
                current.slotCount(), current.filterItems(), current.filterMode(), current.searchResults()));
        List<TerminalViewPayload.VisibleSlot> visibleSlots = view.visibleSlots().stream()
                .filter(slot -> slot.section() != sectionIndex)
                .toList();
        view = new TerminalViewPayload(view.big(), view.scrollOffset(), view.maxScroll(),
                sections, visibleSlots, view.notices(), view.locked(), view.originTargets(),
                view.operationSequence(), view.playerSlots(), view.canMutateInventories(),
                view.advanced(), view.ownerName());
    }

    public void handleViewRequest(TerminalViewRequestPayload request) {
        if (world.isClientSide()) return;
        search = request.search() == null ? "" : request.search().substring(0, Math.min(256, request.search().length()));
        scrollOffset = Math.max(0, request.scrollOffset());
        big = request.big();
        refreshServerView();
    }

    public void refreshServerView()  {
        MenuConnectionLogic.refreshServerView(this);
    }

    void refreshServerView(boolean operationResult)  {
        MenuConnectionLogic.refreshServerView(this, operationResult);
    }

    public void tickConnectionAvailability()  {
        MenuConnectionLogic.tickConnectionAvailability(this);
    }

    List<TerminalConnection> validateConnections(TerminalSavedData data, UUID id)  {
        return MenuConnectionLogic.validateConnections(this, data, id);
    }

    BlockPos firstBrokenOrAnchor(TerminalConnection connection)  {
        return MenuConnectionLogic.firstBrokenOrAnchor(this, connection);
    }

    boolean isReplacement(TerminalConnection connection)  {
        return MenuConnectionLogic.isReplacement(this, connection);
    }

    ServerLevel targetLevel(TerminalConnection connection)  {
        return MenuConnectionLogic.targetLevel(this, connection);
    }

    InventoryAdapter.Resolution resolve(TerminalConnection connection)  {
        return MenuConnectionLogic.resolve(this, connection);
    }

    ConnectionStatus basicAvailabilityStatus(TerminalConnection connection)  {
        return MenuConnectionLogic.basicAvailabilityStatus(this, connection);
    }

    InventoryAdapter.Resolution verifyConnection(TerminalConnection connection, boolean active)  {
        return MenuConnectionLogic.verifyConnection(this, connection, active);
    }

    void updateServerSection(TerminalConnection connection, InventoryAdapter.Resolution resolution)  {
        MenuConnectionLogic.updateServerSection(this, connection, resolution);
    }

    List<ItemStack> snapshotSlots(InventoryAdapter adapter)  {
        return MenuConnectionLogic.snapshotSlots(this, adapter);
    }

    List<Integer> snapshotSlotLimits(InventoryAdapter adapter)  {
        return MenuConnectionLogic.snapshotSlotLimits(this, adapter);
    }

    void sendConnectionStatusUpdate(TerminalConnection connection,
                                            InventoryAdapter.Resolution resolution)  {
        MenuConnectionLogic.sendConnectionStatusUpdate(this, connection, resolution);
    }

    List<TerminalViewPayload.VisibleSlot> visibleSlotsForSection(int targetSection)  {
        return MenuConnectionLogic.visibleSlotsForSection(this, targetSection);
    }

    public int getEffectiveUpgradeLevel() {
        ItemStack stack = terminalStack();
        if (stack.isEmpty()) return 0;
        StorageManagerInventoryCapability upgrades = new StorageManagerInventoryCapability(stack);
        boolean level1 = upgradeLevel(upgrades.getStackInSlot(UpgradeSlotRules.BOTTOM_SLOT)) == UpgradeSlotRules.LEVEL_1;
        boolean level2 = upgradeLevel(upgrades.getStackInSlot(UpgradeSlotRules.MIDDLE_SLOT)) == UpgradeSlotRules.LEVEL_2;
        boolean level3 = upgradeLevel(upgrades.getStackInSlot(UpgradeSlotRules.TOP_SLOT)) == UpgradeSlotRules.LEVEL_3;
        return UpgradeAccessRules.effectiveLevel(level1, level2, level2 && !selectedDimensions().isEmpty(), level3);
    }

    boolean canUseConnectedInventories(ServerPlayer player, boolean notify) {
        UUID id = terminalId();
        UUID owner = id == null ? null : TerminalSavedData.get(player.level()).owner(id);
        if (TerminalOwnershipRules.canUseConnectedInventories(owner, player.getUUID())) return true;
        if (notify) {
            player.sendSystemMessage(Component.translatable("message.simplestoragemanager.terminal_not_owner"));
        }
        return false;
    }

    boolean inventoryLockEnabled(ServerPlayer player) {
        UUID id = terminalId();
        return id != null && TerminalSavedData.get(player.level()).isLocked(id);
    }

    /** Nome exibido do dono do terminal, usado pela GUI quando a protecao de inventarios esta ativa. */
    Component ownerDisplayName(ServerPlayer viewer) {
        // 1.21.8 config uses a plain static accessor instead of the old Forge-style ConfigValue.
        if (!SimplestoragemanagerConfig.protectConnectedInventories()) return Component.empty();
        UUID id = terminalId();
        if (id == null) return Component.empty();
        UUID ownerId = TerminalSavedData.get(viewer.level()).owner(id);
        if (ownerId == null) return Component.empty();
        ServerPlayer owner = viewer.level().getServer().getPlayerList().getPlayer(ownerId);
        if (owner != null) return owner.getDisplayName();
        // 1.21.11: getProfileCache() was replaced by services().nameToIdCache() returning NameAndId.
        NameAndId cached = viewer.level().getServer().services().nameToIdCache().get(ownerId).orElse(null);
        return cached == null ? Component.literal(ownerId.toString()) : Component.literal(cached.name());
    }

    void recordExtraction(ServerPlayer player, TerminalConnection connection, int slot, ItemStack extracted) {
        if (inventoryLockEnabled(player)) {
            TerminalOriginMemory.record(player, terminalId(), connection, slot, extracted);
        }
    }

    // Locked returns merge into matching origin stacks before using empty slots.
    int insertIntoRememberedOrigins(ItemStack stack, int maximum)  {
        return MenuInsertionLogic.insertIntoRememberedOrigins(this, stack, maximum);
    }

    boolean sameOriginConnection(TerminalConnection current, TerminalConnection origin) {
        return current != null && origin != null && current.connectionId().equals(origin.connectionId());
    }

    int insertIntoOriginInventory(InventoryAccess handler, ItemStack stack, int requested,
                                          TerminalConnection connection)  {
        return MenuInsertionLogic.insertIntoOriginInventory(this, handler, stack, requested, connection);
    }

    List<String> selectedDimensions() {
        ItemStack terminal = terminalStack();
        if (terminal.isEmpty()) return List.of();
        ItemStack level2 = new StorageManagerInventoryCapability(terminal)
                .getStackInSlot(UpgradeSlotRules.MIDDLE_SLOT);
        return List.copyOf(level2.getOrDefault(TerminalDataComponents.DIMENSION_SELECTION, List.of()));
    }

    int upgradeLevel(ItemStack stack) {
        if (stack.is(SimplestoragemanagerModItems.INFINITY_UPGRADE)) return UpgradeSlotRules.LEVEL_1;
        if (stack.is(SimplestoragemanagerModItems.DIMENSIONAL_INFINITY_UPGRADE)) return UpgradeSlotRules.LEVEL_2;
        if (stack.is(SimplestoragemanagerModItems.MULTIDIMENSIONAL_INFINITY_UPGRADE)) return UpgradeSlotRules.LEVEL_3;
        return 0;
    }

    boolean canPlaceUpgrade(int slot, int level) {
        StorageManagerInventoryCapability upgrades = new StorageManagerInventoryCapability(terminalStack());
        boolean hasLevel1 = upgradeLevel(upgrades.getStackInSlot(UpgradeSlotRules.BOTTOM_SLOT))
                == UpgradeSlotRules.LEVEL_1;
        boolean hasLevel2 = upgradeLevel(upgrades.getStackInSlot(UpgradeSlotRules.MIDDLE_SLOT))
                == UpgradeSlotRules.LEVEL_2;
        return UpgradeSlotRules.canPlace(slot, level, hasLevel1, hasLevel2);
    }

    boolean canRemoveUpgrade(int slot) {
        StorageManagerInventoryCapability upgrades = new StorageManagerInventoryCapability(terminalStack());
        boolean hasLevel2 = upgradeLevel(upgrades.getStackInSlot(UpgradeSlotRules.MIDDLE_SLOT))
                == UpgradeSlotRules.LEVEL_2;
        boolean hasLevel3 = upgradeLevel(upgrades.getStackInSlot(UpgradeSlotRules.TOP_SLOT))
                == UpgradeSlotRules.LEVEL_3;
        return UpgradeSlotRules.canRemove(slot, hasLevel2, hasLevel3);
    }

    void sendView(ServerPlayer player, boolean operationResult)  {
        MenuConnectionLogic.sendView(this, player, operationResult);
    }

    List<TerminalViewPayload.OriginTarget> originTargetsForView(ServerPlayer player)  {
        return MenuConnectionLogic.originTargetsForView(this, player);
    }

    List<LayoutEntry> layoutEntries(List<TerminalSavedData.Notice> notices)  {
        return MenuConnectionLogic.layoutEntries(this, notices);
    }

    int contentHeight(List<LayoutEntry> entries)  {
        return MenuConnectionLogic.contentHeight(this, entries);
    }

    int sectionHeight(int slotCount)  {
        return MenuConnectionLogic.sectionHeight(this, slotCount);
    }

    Component label(ServerSection section)  {
        return MenuConnectionLogic.label(this, section);
    }

    Component effectiveLabel(TerminalConnection connection, Component fallback)  {
        return MenuConnectionLogic.effectiveLabel(this, connection, fallback);
    }

    String coordinate(TerminalConnection connection)  {
        return MenuConnectionLogic.coordinate(this, connection);
    }

    public void handleStorageClick(ServerPlayer player, TerminalStorageClickPayload click)  {
        MenuTransferLogic.handleStorageClick(this, player, click);
    }

    public void handleShiftDragPreview(ServerPlayer player, TerminalShiftDragPreviewRequestPayload request)  {
        MenuShiftDragLogic.handleShiftDragPreview(this, player, request);
    }

    void handleStorageClickValidated(ServerPlayer player, TerminalStorageClickPayload click)  {
        MenuTransferLogic.handleStorageClickValidated(this, player, click);
    }

    boolean validRemoteTarget(int section, int slot)  {
        return MenuTransferLogic.validRemoteTarget(this, section, slot);
    }

    void handleCreativeMenuDrag(ServerPlayer player, List<Integer> dragSlots)  {
        MenuTransferLogic.handleCreativeMenuDrag(this, player, dragSlots);
    }

    // Shift-drag returns to remembered origins first, then uses one remote target per item type.
    void handleMenuShiftDrag(ServerPlayer player, List<Integer> dragSlots, long previewRequestId)  {
        MenuShiftDragLogic.handleMenuShiftDrag(this, player, dragSlots, previewRequestId);
    }

    List<RemoteDestination> displayedDestinations()  {
        return MenuInsertionLogic.displayedDestinations(this);
    }

    ShiftDragPlanResult buildShiftDragPlan(ServerPlayer player, List<Integer> dragSlots)  {
        return MenuShiftDragLogic.buildShiftDragPlan(this, player, dragSlots);
    }

    ShiftDragPlanResult buildPlayerInventoryShiftDragPlan(ServerPlayer player, List<Integer> dragSlots)  {
        return MenuShiftDragLogic.buildPlayerInventoryShiftDragPlan(this, player, dragSlots);
    }

    ShiftDragPlanResult buildSpecialSlotExtractionPlan(ServerPlayer player, List<Integer> dragSlots)  {
        return MenuShiftDragLogic.buildSpecialSlotExtractionPlan(this, player, dragSlots);
    }

    List<PreviewTarget> shiftDragPreviewTargets()  {
        return MenuShiftDragLogic.shiftDragPreviewTargets(this);
    }

    InventoryAdapter resolvePreviewAdapter(TerminalConnection connection,
                                                    Map<UUID, InventoryAdapter> resolved)  {
        return MenuShiftDragLogic.resolvePreviewAdapter(this, connection, resolved);
    }

    int simulatedShiftDragTotalLimit(PreviewTarget target, ItemStack existing, ItemStack incoming)  {
        return MenuShiftDragLogic.simulatedShiftDragTotalLimit(this, target, existing, incoming);
    }

    void executeShiftDragPlan(ServerPlayer player, ShiftDragPlanResult result)  {
        MenuShiftDragLogic.executeShiftDragPlan(this, player, result);
    }

    void executeSpecialSlotExtractionPlan(ServerPlayer player, ShiftDragPlanResult result)  {
        MenuShiftDragLogic.executeSpecialSlotExtractionPlan(this, player, result);
    }

    int insertShiftDragSlot(PreviewTarget target, ItemStack stack, int requested)  {
        return MenuShiftDragLogic.insertShiftDragSlot(this, target, stack, requested);
    }





    record PreviewTarget(int section, int slot, int handlerSlot, InventoryAdapter adapter) { }

    record ShiftDragPlanResult(boolean complete, ShiftDragPlanner.Plan plan,
                                       Map<Long, PreviewTarget> targets,
                                       Map<Integer, Slot> playerDestinations,
                                       Map<Integer, ItemStack> sourceStacks,
                                       List<ItemStack> itemTypes,
                                       ShiftDragSnapshot snapshot,
                                       boolean playerDestinationPlan) {
        static ShiftDragPlanResult incomplete() {
            return new ShiftDragPlanResult(false, null, Map.of(), Map.of(), Map.of(),
                    List.of(), null, false);
        }
    }

    record SourceSnapshot(int menuSlot, ItemStack stack) {
        SourceSnapshot {
            stack = stack.copy();
        }
    }

    record DestinationSnapshot(int section, int slot, UUID connectionId, int handlerSlot,
                                       ItemStack stack, int slotLimit,
                                       TerminalConnection.ImplementationKind implementationKind) {
        DestinationSnapshot {
            stack = stack.copy();
        }
    }

    record PlayerDestinationSnapshot(int menuSlot, ItemStack stack, int slotLimit,
                                             Map<Integer, Integer> maxCounts) {
        PlayerDestinationSnapshot {
            stack = stack.copy();
            maxCounts = Map.copyOf(maxCounts);
        }
    }

    record ShiftDragSnapshot(List<SourceSnapshot> sources,
                                     List<DestinationSnapshot> destinations,
                                     List<PlayerDestinationSnapshot> playerDestinations,
                                     ShiftDragPlanner.Plan plan) {
        ShiftDragSnapshot {
            sources = List.copyOf(sources);
            destinations = List.copyOf(destinations);
            playerDestinations = List.copyOf(playerDestinations);
        }

        boolean matches(ShiftDragSnapshot other) {
            if (other == null || !plan.equals(other.plan)
                    || sources.size() != other.sources.size()
                    || destinations.size() != other.destinations.size()
                    || playerDestinations.size() != other.playerDestinations.size()) return false;
            for (int i = 0; i < sources.size(); i++) {
                SourceSnapshot current = sources.get(i);
                SourceSnapshot previous = other.sources.get(i);
                if (current.menuSlot() != previous.menuSlot()
                        || !shiftDragTransferStackMatches(current.stack(), previous.stack())) return false;
            }
            for (int i = 0; i < destinations.size(); i++) {
                DestinationSnapshot current = destinations.get(i);
                DestinationSnapshot previous = other.destinations.get(i);
                if (current.section() != previous.section() || current.slot() != previous.slot()
                        || !current.connectionId().equals(previous.connectionId())
                        || current.handlerSlot() != previous.handlerSlot()
                        || current.slotLimit() != previous.slotLimit()
                        || current.implementationKind() != previous.implementationKind()
                        || !shiftDragTransferStackMatches(current.stack(), previous.stack())) return false;
            }
            for (int i = 0; i < playerDestinations.size(); i++) {
                PlayerDestinationSnapshot current = playerDestinations.get(i);
                PlayerDestinationSnapshot previous = other.playerDestinations.get(i);
                if (current.menuSlot() != previous.menuSlot()
                        || current.slotLimit() != previous.slotLimit()
                        || !current.maxCounts().equals(previous.maxCounts())
                        || !shiftDragTransferStackMatches(current.stack(), previous.stack())) return false;
            }
            return true;
        }

        static boolean shiftDragTransferStackMatches(ItemStack current, ItemStack previous) {
            if (current.isEmpty() || previous.isEmpty()) return current.isEmpty() && previous.isEmpty();
            if (current.getCount() != previous.getCount()) return false;
            // The shift-drag transfer only depends on the item identity and the quantity being moved.
            // Internal mutable state of an item (such as stored energy) may change after the preview and
            // does not invalidate an otherwise valid transfer on its own.
            return current.getItem() == previous.getItem();
        }
    }

    // Apply origin-lock routing before the ordinary clicked-slot operation.
    void clickRemote(InventoryAdapter adapter, int slot, int button)  {
        MenuTransferLogic.clickRemote(this, adapter, slot, button);
    }

    List<TerminalOriginMemory.OriginRecord> matchingOriginRecords(
            ServerPlayer player, UUID id, ItemStack stack)  {
        return MenuTransferLogic.matchingOriginRecords(this, player, id, stack);
    }

    void consumeOriginRecords(ServerPlayer player, UUID id,
                                      List<TerminalOriginMemory.OriginRecord> records, int count)  {
        MenuTransferLogic.consumeOriginRecords(this, player, id, records, count);
    }

    void consumeMatchingOriginRecords(ServerPlayer player, UUID id, ItemStack stack, int count)  {
        MenuTransferLogic.consumeMatchingOriginRecords(this, player, id, stack, count);
    }

    void discardOriginRecords(ServerPlayer player, UUID id,
                                      List<TerminalOriginMemory.OriginRecord> records)  {
        MenuTransferLogic.discardOriginRecords(this, player, id, records);
    }

    // Manual clicks retain vanilla left/right behavior on the requested remote slot.
    int clickRemoteAtSlot(InventoryAdapter adapter, int slot, int button)  {
        return MenuTransferLogic.clickRemoteAtSlot(this, adapter, slot, button);
    }

    int swapRemoteSlot(InventoryAdapter adapter, int slot, ItemStack carried, int button)  {
        return MenuTransferLogic.swapRemoteSlot(this, adapter, slot, carried, button);
    }

    int swapSophisticatedRemoteSlot(InventoryAdapter adapter, int slot, InventoryAccess handler,
                                            ItemStack carried, ItemStack existing)  {
        return MenuTransferLogic.swapSophisticatedRemoteSlot(this, adapter, slot, handler, carried, existing);
    }

    // Sophisticated não tem API Fabric confirmada; Storage Drawers usa a capacidade Chameleon.
    boolean supportsSophisticatedManualClick(InventoryAdapter adapter, int slot)  {
        return MenuTransferLogic.supportsSophisticatedManualClick(this, adapter, slot);
    }

    boolean supportsStorageDrawersManualClick(InventoryAdapter adapter, int slot)  {
        return MenuTransferLogic.supportsStorageDrawersManualClick(this, adapter, slot);
    }

    int manualRemoteCapacity(InventoryAdapter adapter, int slot, ItemStack carried)  {
        return MenuTransferLogic.manualRemoteCapacity(this, adapter, slot, carried);
    }

    void returnToRemoteSlot(InventoryAccess handler, int slot, ItemStack stack,
                                    TerminalConnection connection)  {
        MenuInsertionLogic.returnToRemoteSlot(this, handler, slot, stack, connection);
    }

    ItemStack extractRemoteSlot(InventoryAccess handler, int slot, int requested,
                                        TerminalConnection connection)  {
        return MenuInsertionLogic.extractRemoteSlot(this, handler, slot, requested, connection);
    }

    // Locked terminals: a manual drag without shift may only start inside the origin
    // inventory of the cursor stack; starts elsewhere are cancelled before execution.
    boolean isOriginLockedDragStartAllowed(ServerPlayer player, ItemStack carried,
                                                   List<TerminalStorageClickPayload.SlotTarget> dragTargets)  {
        return MenuTransferLogic.isOriginLockedDragStartAllowed(this, player, carried, dragTargets);
    }

    TerminalConnection dragStartConnection(
            TerminalStorageClickPayload.SlotTarget target)  {
        return MenuTransferLogic.dragStartConnection(this, target);
    }

    // Remote drag targets are resolved and mutated as one server-side operation.
    void handleRemoteDrag(ServerPlayer player, TerminalStorageClickPayload click)  {
        MenuTransferLogic.handleRemoteDrag(this, player, click);
    }

    int insertManualRemoteSlot(ManualRemoteDestination destination, ItemStack carried, int requested)  {
        return MenuTransferLogic.insertManualRemoteSlot(this, destination, carried, requested);
    }

    void handleRemoteShiftDrag(ServerPlayer player, TerminalStorageClickPayload click)  {
        MenuTransferLogic.handleRemoteShiftDrag(this, player, click);
    }

    void fillRemoteSlotCreative(ManualRemoteDestination destination, ItemStack stack)  {
        MenuTransferLogic.fillRemoteSlotCreative(this, destination, stack);
    }

    boolean canAcceptRemoteSlot(InventoryAccess handler, int slot, ItemStack stack)  {
        return MenuInsertionLogic.canAcceptRemoteSlot(this, handler, slot, stack);
    }

    int insertRemoteSlot(InventoryAccess handler, int slot, ItemStack carried, int requested,
                                 TerminalConnection connection)  {
        return MenuInsertionLogic.insertRemoteSlot(this, handler, slot, carried, requested, connection);
    }

    boolean filterAllowsInsertion(TerminalConnection connection, ItemStack stack)  {
        return MenuInsertionLogic.filterAllowsInsertion(this, connection, stack);
    }

    boolean moveRemoteToPlayer(ServerPlayer player, InventoryAdapter adapter, int slot)  {
        return MenuInsertionLogic.moveRemoteToPlayer(this, player, adapter, slot);
    }

    int simulatePlayerInsertion(ItemStack stack, int requested)  {
        return MenuInsertionLogic.simulatePlayerInsertion(this, stack, requested);
    }

    int simulateIntoPlayerRange(ItemStack stack, int requested, int start, int end)  {
        return MenuInsertionLogic.simulateIntoPlayerRange(this, stack, requested, start, end);
    }

    List<RemoteDestination> destinationsFor(InventoryAccess handler, int start, int end,
                                                    TerminalConnection connection)  {
        return MenuInsertionLogic.destinationsFor(this, handler, start, end, connection);
    }

    int insertIntoDestinations(ItemStack stack, int requested, List<RemoteDestination> destinations)  {
        return MenuInsertionLogic.insertIntoDestinations(this, stack, requested, destinations);
    }

    int insertIntoDestinations(ItemStack stack, int requested, List<RemoteDestination> destinations,
                                       boolean emptySlotsOnly)  {
        return MenuInsertionLogic.insertIntoDestinations(this, stack, requested, destinations, emptySlotsOnly);
    }

    int simulateIntoDestinations(ItemStack stack, int requested,
                                         List<RemoteDestination> destinations)  {
        return MenuInsertionLogic.simulateIntoDestinations(this, stack, requested, destinations);
    }

    boolean isValidRemainder(ItemStack original, int offeredCount, ItemStack remainder)  {
        return MenuInsertionLogic.isValidRemainder(this, original, offeredCount, remainder);
    }

    public void handleRename(ServerPlayer player, TerminalRenamePayload payload)  {
        MenuOrganizationLogic.handleRename(this, player, payload);
    }

    public void handleFilterSave(ServerPlayer player, TerminalFilterSavePayload payload)  {
        MenuOrganizationLogic.handleFilterSave(this, player, payload);
    }

    public void handleOrganize(ServerPlayer player, int section, int option)  {
        MenuOrganizationLogic.handleOrganize(this, player, section, option);
    }

    void broadcastOrganizeToTerminalViewers(ServerPlayer requester, UUID connectionId)  {
        MenuOrganizationLogic.broadcastOrganizeToTerminalViewers(this, requester, connectionId);
    }

    void broadcastFilterToTerminalViewers(ServerPlayer requester, UUID connectionId)  {
        MenuOrganizationLogic.broadcastFilterToTerminalViewers(this, requester, connectionId);
    }

    void broadcastRenameToTerminalViewers(ServerPlayer requester)  {
        MenuOrganizationLogic.broadcastRenameToTerminalViewers(this, requester);
    }

    public void dismissNotice(ServerPlayer player, TerminalNoticeDismissPayload payload)  {
        MenuOrganizationLogic.dismissNotice(this, player, payload);
    }

    @Override
    public void slotsChanged(Container container)  {
        super.slotsChanged(container);
        MenuCraftingLogic.slotsChanged(this, container);
    }

    @Override
    public void removed(Player player) {
        closed = true;
        passiveCheckTicks = 0;
        if (!world.isClientSide() && player == entity) {
            returnCraftingItems(player, true);
        }
        super.removed(player);
    }

    void returnCraftingItems(Player player, boolean dropRemainder)  {
        MenuCraftingLogic.returnCraftingItems(this, player, dropRemainder);
    }

    void insertIntoPlayerInventory(ItemStack stack)  {
        MenuCraftingLogic.insertIntoPlayerInventory(this, stack);
    }

    ItemStack insertIntoConnectedInventories(ItemStack stack)  {
        return MenuCraftingLogic.insertIntoConnectedInventories(this, stack);
    }

    ItemStack insertIntoConnectedInventories(ItemStack stack, boolean notify)  {
        return MenuCraftingLogic.insertIntoConnectedInventories(this, stack, notify);
    }

    ItemStack insertIntoDisplayedConnections(ItemStack stack)  {
        return MenuCraftingLogic.insertIntoDisplayedConnections(this, stack);
    }

    void addDisplayedDestination(List<RemoteDestination> destinations, TerminalConnection connection, int slot) {
        InventoryAdapter.Resolution resolution = verifyConnection(connection, true);
        InventoryAdapter adapter = resolution.adapter();
        if (resolution.status() != ConnectionStatus.AVAILABLE || adapter == null || slot >= adapter.getSlots()) {
            return;
        }
        destinations.add(new RemoteDestination(adapter.handler(), slot, connection));
    }


    ItemStack quickMoveCraftingResult(Player player)  {
        return MenuCraftingLogic.quickMoveCraftingResult(this, player);
    }

    CraftingOutputInsertion insertCraftingOutput(Player player, ItemStack output,
                                                         ConnectedDestination previousRemote)  {
        return MenuCraftingLogic.insertCraftingOutput(this, player, output, previousRemote);
    }

    boolean canInsertConnectedStack(ConnectedDestination destination, ItemStack stack)  {
        return MenuCraftingLogic.canInsertConnectedStack(this, destination, stack);
    }

    @Override
    public boolean stillValid(Player player) {
        if (!player.isAlive() || player.isRemoved()) return false;
        if (pinnedEntity != null) {
            return !pinnedEntity.isRemoved() && pinnedEntity.distanceToSqr(player) <= 64.0
                    && pinnedEntity.getPinnedStack().is(SimplestoragemanagerModItems.STORAGE_MANAGER);
        }
        return player.getItemInHand(hand).is(SimplestoragemanagerModItems.STORAGE_MANAGER);
    }

    @Override
    public void broadcastChanges() {
        if (pinnedEntity != null && !world.isClientSide()) pinnedEntity.syncPinnedStack();
        super.broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)  {
        return MenuCraftingLogic.quickMoveStack(this, player, index);
    }

    ItemStack quickMoveUpgrade(Player player, int index)  {
        return MenuCraftingLogic.quickMoveUpgrade(this, player, index);
    }

    ItemStack quickMoveOutsideSlot(Player player, int index)  {
        return MenuCraftingLogic.quickMoveOutsideSlot(this, player, index);
    }

    Slot findPlayerSlot(int start, int end, ItemStack stack)  {
        return MenuCraftingLogic.findPlayerSlot(this, start, end, stack);
    }

    ItemStack putInSlot(Slot destination, ItemStack stack)  {
        return MenuCraftingLogic.putInSlot(this, destination, stack);
    }

    ConnectedDestination findConnectedSlot(ServerPlayer player, ItemStack stack)  {
        return MenuCraftingLogic.findConnectedSlot(this, player, stack);
    }

    InventoryAccess playerRangeHandler(int start, int end, ItemStack limitItem)  {
        return MenuCraftingLogic.playerRangeHandler(this, start, end, limitItem);
    }

    record ConnectedDestination(InventoryAccess handler, int slot, TerminalConnection connection) { }
    record CraftingOutputInsertion(boolean inserted, ConnectedDestination remoteDestination) { }
    record RemoteDestination(InventoryAccess handler, int slot, TerminalConnection connection) { }
    record ManualRemoteDestination(
            InventoryAdapter adapter, int slot, boolean directManual, int capacity) { }

    @Override
    public boolean canDragTo(Slot slot) {
        return slot.index >= mainInventoryStart && slot.index < hotbarStart + 9
                && !isTerminalSlot(slot.index)
                || slot.index >= craftingGridStart && slot.index < craftingGridStart + 9;
    }

    @Override
    public Map<Integer, Slot> getSlots() { return Collections.unmodifiableMap(customSlots); }
    @Override
    public Map<String, Object> getMenuState() { return menuState; }

    record ServerSection(TerminalConnection connection, ConnectionStatus status, Component label,
                                 int slotCount, List<ItemStack> contents, List<Integer> slotLimits,
                                 List<SearchEntry> searchResults) {
        ItemStack stackAt(int slot) {
            if (!searchResults.isEmpty()) return searchResults.get(slot).stack();
            return slot >= contents.size() ? ItemStack.EMPTY : contents.get(slot);
        }

        int slotLimitAt(int slot, ItemStack stack) {
            if (!searchResults.isEmpty()) return searchResults.get(slot).slotLimit();
            return slot >= slotLimits.size() ? stack.getMaxStackSize() : slotLimits.get(slot);
        }
    }

    record LayoutEntry(int sectionIndex, ServerSection section, TerminalSavedData.Notice notice) {
        static LayoutEntry section(int index, ServerSection section) {
            return new LayoutEntry(index, section, null);
        }

        static LayoutEntry notice(TerminalSavedData.Notice notice) {
            return new LayoutEntry(-1, null, notice);
        }
    }

    record SearchEntry(TerminalConnection connection, int slot, ItemStack stack, int slotLimit) { }

    static final class ComponentText {
        static String statusLabel(ConnectionStatus status) {
            return net.minecraft.network.chat.Component.translatable(switch (status) {
                case CHUNK_UNLOADED -> "screen.simplestoragemanager.chunk_unloaded";
                case DIMENSION_MISSING -> "screen.simplestoragemanager.dimension_missing";
                case BLOCK_REMOVED -> "screen.simplestoragemanager.connection_lost";
                case BASIC_UNAVAILABLE -> "screen.simplestoragemanager.connection_lost";
                case AVAILABLE -> "screen.simplestoragemanager.search_results";
            }).getString();
        }
    }

    static final class ResourceKeyParser {
        static void dismiss(TerminalSavedData data, UUID id, TerminalNoticeDismissPayload payload) {
            data.dismissNotice(id, net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                    net.minecraft.resources.Identifier.parse(payload.dimension())), payload.pos());
        }
    }
}
