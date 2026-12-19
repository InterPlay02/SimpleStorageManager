package net.interplay.simplestoragemanager.world.inventory;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandler;

import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.access.InventoryAdapter;
import net.interplay.simplestoragemanager.config.SimplestoragemanagerConfig;
import net.interplay.simplestoragemanager.data.TerminalConnection;
import net.interplay.simplestoragemanager.data.TerminalDataComponents;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.interplay.simplestoragemanager.entity.PinnedTerminalEntity;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModMenus;
import net.interplay.simplestoragemanager.item.inventory.StorageManagerInventoryCapability;
import net.interplay.simplestoragemanager.logic.ShiftDragPlanner;
import net.interplay.simplestoragemanager.logic.TerminalOwnershipRules;
import net.interplay.simplestoragemanager.logic.UpgradeSlotRules;
import net.interplay.simplestoragemanager.network.TerminalFilterSavePayload;
import net.interplay.simplestoragemanager.network.TerminalNoticeDismissPayload;
import net.interplay.simplestoragemanager.network.TerminalRenamePayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewRequestPayload;
import net.interplay.simplestoragemanager.network.TerminalStorageClickPayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;
import net.interplay.simplestoragemanager.network.TerminalViewRequestPayload;
import net.interplay.simplestoragemanager.world.TerminalOriginMemory;
import net.interplay.simplestoragemanager.world.TerminalSavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Menu for the terminal. Remote inventories are data snapshots, never menu slots.
 *
 * <p>The original monolith is split into package-private {@code Menu*Logic} helpers; this
 * class keeps the public API (constructors, slot indices, click dispatch and getters)
 * unchanged.</p>
 */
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
    /** Number of player inventory slots tracked for JEI (27 main + 9 hotbar). */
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
    @SuppressWarnings("unused")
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

    public StorageManagerGUIMenu(int id, Inventory inventory, FriendlyByteBuf extraData) {
        this(id, inventory, readHand(extraData), readPinnedEntity(extraData, inventory));
    }

    public StorageManagerGUIMenu(int id, Inventory inventory, InteractionHand hand) {
        this(id, inventory, hand, null);
    }

    public StorageManagerGUIMenu(int id, Inventory inventory, InteractionHand hand, PinnedTerminalEntity pinnedEntity) {
        super(SimplestoragemanagerModMenus.STORAGE_MANAGER_GUI.get(), id);
        this.entity = inventory.player;
        this.world = entity.level();
        this.hand = hand;
        this.pinnedEntity = pinnedEntity;
        if (!world.isClientSide) {
            terminalId = terminalId();
            MenuConnectionLogic.refreshServerView(this, false);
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
                return !world.isClientSide;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                if (!world.isClientSide && !stack.isEmpty()) {
                    CompoundTag tag = stack.getTag();
                    UUID sourceId = TerminalDataComponents.getCopySource(stack);
                    UUID newId = TerminalDataComponents.getTerminalId(stack);
                    if (tag != null && sourceId != null && newId != null
                            && player instanceof ServerPlayer serverPlayer) {
                        TerminalSavedData.get(serverPlayer.serverLevel()).copyTerminalData(sourceId, newId);
                    }
                    // The marker is one-shot: never let it leak into the player's inventory.
                    TerminalDataComponents.clearCopySource(stack);
                }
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

    private void addGuiSlot(Slot slot) {
        addSlot(slot);
        customSlots.put(slot.index, slot);
    }

    private static InteractionHand readHand(FriendlyByteBuf buffer) {
        return buffer != null && buffer.readableBytes() > 0 && buffer.readByte() == 1
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    private static PinnedTerminalEntity readPinnedEntity(FriendlyByteBuf buffer, Inventory inventory) {
        if (buffer == null || !buffer.isReadable() || !buffer.readBoolean()) return null;
        net.minecraft.world.entity.Entity entity = inventory.player.level().getEntity(buffer.readInt());
        return entity instanceof PinnedTerminalEntity pinned ? pinned : null;
    }

    public ItemStack terminalStack() {
        ItemStack stack = pinnedEntity == null ? entity.getItemInHand(hand) : pinnedEntity.getPinnedStack();
        return stack.is(SimplestoragemanagerModItems.STORAGE_MANAGER.get()) ? stack : ItemStack.EMPTY;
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
        UUID id = TerminalDataComponents.getTerminalId(stack);
        if (id == null && !world.isClientSide) {
            id = UUID.randomUUID();
            TerminalDataComponents.setTerminalId(stack, id);
            if (pinnedEntity != null) pinnedEntity.setPinnedStack(stack);
            else entity.getInventory().setChanged();
        }
        // Complete a copy whose result was taken from a vanilla crafting menu (which never
        // calls the result-slot handler): copy the source data once, on first open.
        UUID copySource = TerminalDataComponents.getCopySource(stack);
        if (!world.isClientSide && id != null && copySource != null && entity instanceof ServerPlayer serverPlayer) {
            TerminalSavedData.get(serverPlayer.serverLevel()).copyTerminalData(copySource, id);
            TerminalDataComponents.clearCopySource(stack);
            if (pinnedEntity != null) pinnedEntity.setPinnedStack(stack);
            else entity.getInventory().setChanged();
        }
        terminalId = id;
        return id;
    }

    public boolean isTerminalSlot(int slotId) {
        if (pinnedEntity != null) return false;
        if (hand == InteractionHand.OFF_HAND) return slotId == offhandIndex;
        return slotId == hotbarStart + entity.getInventory().selected;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (isTerminalSlot(slotId)) return;
        if (slotId >= armorStart && slotId < armorStart + 4) {
            ItemStack previousArmor = slots.get(slotId).getItem().copy();
            super.clicked(slotId, button, clickType, player);
            ItemStack equipped = slots.get(slotId).getItem();
            if (!world.isClientSide && !equipped.isEmpty() && !ItemStack.matches(previousArmor, equipped)) {
                playArmorEquipSound(player, equipped);
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    private void playArmorEquipSound(Player player, ItemStack equipped) {
        Equipable equipable = Equipable.get(equipped);
        if (equipable != null) {
            player.playNotifySound(equipable.getEquipSound(), SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    public void clearCraftingGrid(ServerPlayer player) {
        if (world.isClientSide || !stillValid(player)) return;
        MenuCraftingLogic.returnCraftingItems(this, player, false);
        broadcastChanges();
        broadcastFullState();
        MenuConnectionLogic.refreshServerView(this, false);
    }

    public void toggleInventoryLock(ServerPlayer player) {
        if (world.isClientSide || !stillValid(player) || !canUseConnectedInventories(player, true)) return;
        UUID id = terminalId();
        if (id == null) return;
        TerminalSavedData data = TerminalSavedData.get(player.serverLevel());
        boolean locked = !data.isLocked(id);
        data.setLocked(id, locked);
        if (!locked) TerminalOriginMemory.clearTerminal(player, id);
        MenuConnectionLogic.refreshServerView(this, false);
    }

    public TerminalViewPayload view() { return view; }

    public void applyView(TerminalViewPayload payload) {
        if (world.isClientSide && payload.operationSequence() < appliedOperationSequence) return;
        if (world.isClientSide) appliedOperationSequence = payload.operationSequence();
        view = payload;
        if (world.isClientSide) {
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
        if (world.isClientSide) return;
        search = request.search() == null ? "" : request.search().substring(0, Math.min(256, request.search().length()));
        scrollOffset = Math.max(0, request.scrollOffset());
        big = request.big();
        MenuConnectionLogic.refreshServerView(this, false);
    }

    public void refreshServerView() {
        MenuConnectionLogic.refreshServerView(this, false);
    }

    public void tickConnectionAvailability() {
        MenuConnectionLogic.tickConnectionAvailability(this);
    }

    public int getEffectiveUpgradeLevel() {
        return MenuConnectionLogic.effectiveUpgradeLevel(this);
    }

    /** Nome exibido do dono do terminal, usado pela GUI quando a protecao de inventarios esta ativa. */
    Component ownerDisplayName(ServerPlayer viewer) {
        if (!SimplestoragemanagerConfig.PROTECT_CONNECTED_INVENTORIES.get()) return Component.empty();
        UUID id = terminalId();
        if (id == null) return Component.empty();
        UUID ownerId = TerminalSavedData.get(viewer.serverLevel()).owner(id);
        if (ownerId == null) return Component.empty();
        ServerPlayer owner = viewer.getServer().getPlayerList().getPlayer(ownerId);
        if (owner != null) return owner.getDisplayName();
        var profile = viewer.getServer().getProfileCache().get(ownerId).orElse(null);
        return profile == null ? Component.literal(ownerId.toString()) : Component.literal(profile.getName());
    }

    boolean canUseConnectedInventories(ServerPlayer player, boolean notify) {
        UUID id = terminalId();
        UUID owner = id == null ? null : TerminalSavedData.get(player.serverLevel()).owner(id);
        if (TerminalOwnershipRules.canUseConnectedInventories(owner, player.getUUID())) return true;
        if (notify) {
            player.sendSystemMessage(Component.translatable("message.simplestoragemanager.terminal_not_owner"));
        }
        return false;
    }

    boolean inventoryLockEnabled(ServerPlayer player) {
        UUID id = terminalId();
        return id != null && TerminalSavedData.get(player.serverLevel()).isLocked(id);
    }

    void recordExtraction(ServerPlayer player, TerminalConnection connection, int slot, ItemStack extracted) {
        if (inventoryLockEnabled(player)) {
            TerminalOriginMemory.record(player, terminalId(), connection, slot, extracted);
        }
    }

    static boolean sameOriginConnection(TerminalConnection current, TerminalConnection origin) {
        return current != null && origin != null && current.connectionId().equals(origin.connectionId());
    }

    List<String> selectedDimensions() {
        ItemStack terminal = terminalStack();
        if (terminal.isEmpty()) return List.of();
        ItemStack level2 = new StorageManagerInventoryCapability(terminal)
                .getStackInSlot(UpgradeSlotRules.MIDDLE_SLOT);
        return List.copyOf(TerminalDataComponents.getDimensionSelection(level2));
    }

    int upgradeLevel(ItemStack stack) {
        if (stack.is(SimplestoragemanagerModItems.INFINITY_UPGRADE.get())) return UpgradeSlotRules.LEVEL_1;
        if (stack.is(SimplestoragemanagerModItems.DIMENSIONAL_INFINITY_UPGRADE.get())) return UpgradeSlotRules.LEVEL_2;
        if (stack.is(SimplestoragemanagerModItems.MULTIDIMENSIONAL_INFINITY_UPGRADE.get())) return UpgradeSlotRules.LEVEL_3;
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

    public void handleStorageClick(ServerPlayer player, TerminalStorageClickPayload click) {
        MenuTransferLogic.handleStorageClick(this, player, click);
    }

    public void handleShiftDragPreview(ServerPlayer player, TerminalShiftDragPreviewRequestPayload request) {
        MenuShiftDragLogic.handleShiftDragPreview(this, player, request);
    }

    public void handleRename(ServerPlayer player, TerminalRenamePayload payload) {
        MenuOrganizationLogic.handleRename(this, player, payload);
    }

    public void handleFilterSave(ServerPlayer player, TerminalFilterSavePayload payload) {
        MenuOrganizationLogic.handleFilterSave(this, player, payload);
    }

    public void handleOrganize(ServerPlayer player, int section, int option) {
        MenuOrganizationLogic.handleOrganize(this, player, section, option);
    }

    public void dismissNotice(ServerPlayer player, TerminalNoticeDismissPayload payload) {
        MenuOrganizationLogic.dismissNotice(this, player, payload);
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        MenuCraftingLogic.slotsChanged(this, container);
    }

    @Override
    public void removed(Player player) {
        closed = true;
        passiveCheckTicks = 0;
        if (!world.isClientSide && player == entity) {
            MenuCraftingLogic.returnCraftingItems(this, player, true);
        }
        super.removed(player);
    }

    @Override
    public boolean stillValid(Player player) {
        if (!player.isAlive() || player.isRemoved()) return false;
        if (pinnedEntity != null) {
            return !pinnedEntity.isRemoved() && pinnedEntity.distanceToSqr(player) <= 64.0
                    && pinnedEntity.getPinnedStack().is(SimplestoragemanagerModItems.STORAGE_MANAGER.get());
        }
        return player.getItemInHand(hand).is(SimplestoragemanagerModItems.STORAGE_MANAGER.get());
    }

    @Override
    public void broadcastChanges() {
        if (pinnedEntity != null && !world.isClientSide) pinnedEntity.syncPinnedStack();
        super.broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return MenuCraftingLogic.quickMoveStack(this, player, index);
    }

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

    record ConnectedDestination(IItemHandler handler, int slot, TerminalConnection connection) { }
    record CraftingOutputInsertion(boolean inserted, ConnectedDestination remoteDestination) { }
    record RemoteDestination(IItemHandler handler, int slot, TerminalConnection connection) { }
    record ManualRemoteDestination(InventoryAdapter adapter, int slot, boolean directManual, int capacity) { }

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
                        || !MenuShiftDragLogic.stackMatches(current.stack(), previous.stack())) return false;
            }
            for (int i = 0; i < destinations.size(); i++) {
                DestinationSnapshot current = destinations.get(i);
                DestinationSnapshot previous = other.destinations.get(i);
                if (current.section() != previous.section() || current.slot() != previous.slot()
                        || !current.connectionId().equals(previous.connectionId())
                        || current.handlerSlot() != previous.handlerSlot()
                        || current.slotLimit() != previous.slotLimit()
                        || current.implementationKind() != previous.implementationKind()
                        || !MenuShiftDragLogic.stackMatches(current.stack(), previous.stack())) return false;
            }
            for (int i = 0; i < playerDestinations.size(); i++) {
                PlayerDestinationSnapshot current = playerDestinations.get(i);
                PlayerDestinationSnapshot previous = other.playerDestinations.get(i);
                if (current.menuSlot() != previous.menuSlot()
                        || current.slotLimit() != previous.slotLimit()
                        || !current.maxCounts().equals(previous.maxCounts())
                        || !MenuShiftDragLogic.stackMatches(current.stack(), previous.stack())) return false;
            }
            return true;
        }
    }

    static final class ComponentText {
        static String statusLabel(ConnectionStatus status) {
            return Component.translatable(switch (status) {
                case CHUNK_UNLOADED -> "screen.simplestoragemanager.chunk_unloaded";
                case DIMENSION_MISSING -> "screen.simplestoragemanager.dimension_missing";
                case BLOCK_REMOVED -> "screen.simplestoragemanager.connection_lost";
                case BASIC_UNAVAILABLE -> "screen.simplestoragemanager.connection_lost";
                case AVAILABLE -> "screen.simplestoragemanager.search_results";
            }).getString();
        }
    }
}
