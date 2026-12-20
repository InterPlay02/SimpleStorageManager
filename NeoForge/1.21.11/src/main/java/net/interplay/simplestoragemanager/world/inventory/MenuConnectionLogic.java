package net.interplay.simplestoragemanager.world.inventory;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.core.component.DataComponents;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;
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

import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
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
import net.interplay.simplestoragemanager.integration.SophisticatedStorageManualClicks;
import net.interplay.simplestoragemanager.integration.StorageDrawersManualClicks;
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
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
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
import static net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu.*;

/** Responsibilities extracted from {@link StorageManagerGUIMenu} (NeoForge 1.21.11 port). */
final class MenuConnectionLogic {
    private MenuConnectionLogic() { }

    static void refreshServerView(StorageManagerGUIMenu menu) {
refreshServerView(menu, false);
    }

    static void refreshServerView(StorageManagerGUIMenu menu, boolean operationResult) {
        Map<TerminalConnection, ConnectionStatus> connectionStatuses = menu.connectionStatuses;
        final Player entity = menu.entity;
        String search = menu.search;
        List<ServerSection> serverSections = menu.serverSections;
        UUID terminalId = menu.terminalId;
        final Level world = menu.world;
if (world.isClientSide() || !(entity instanceof ServerPlayer player)) return;
        menu.terminalId = menu.terminalId();
        if (terminalId == null) return;
        TerminalSavedData data = TerminalSavedData.get(player.level());
        List<TerminalConnection> connections = validateConnections(menu, data, terminalId);
        List<ServerSection> sections = new ArrayList<>();
        Map<TerminalConnection, ConnectionStatus> statuses = new HashMap<>();
        if (search.isBlank()) {
            for (TerminalConnection connection : connections) {
                InventoryAdapter.Resolution resolution = resolve(menu, connection);
                statuses.put(connection, resolution.status());
                InventoryAdapter adapter = resolution.adapter();
                int slotCount = adapter == null ? connection.lastSlotCount() : adapter.getSlots();
                Component fallback = adapter == null
                        ? Component.literal(ComponentText.statusLabel(resolution.status())) : adapter.displayName();
                sections.add(new ServerSection(connection, resolution.status(), effectiveLabel(menu, connection, fallback),
                        slotCount, snapshotSlots(menu, adapter), snapshotSlotLimits(menu, adapter), List.of()));
            }
        } else if (search.startsWith("@")) {
            // Busca por mod: exibe os itens do mod indicado em "Resultados da Busca".
            // O texto depois de "@" pode ser o identificador (namespace/mod id) ou o
            // nome de exibicao do mod; a comparacao ignora maiusculas e minusculas.
            String modTerm = search.substring(1).trim();
            List<SearchEntry> results = new ArrayList<>();
            if (!modTerm.isBlank()) {
                Map<String, String> modDisplayByNamespace = new HashMap<>();
                for (ModContainer container : ModList.get().getSortedMods()) {
                    String ns = container.getModId();
                    String display = container.getModInfo() == null ? null : container.getModInfo().getDisplayName();
                    if (ns != null) modDisplayByNamespace.put(ns, display);
                }
                for (TerminalConnection connection : connections) {
                    InventoryAdapter.Resolution resolution = resolve(menu, connection);
                    statuses.put(connection, resolution.status());
                    if (resolution.status() != ConnectionStatus.AVAILABLE || resolution.adapter() == null) continue;
                    for (int slot = 0; slot < resolution.adapter().getSlots(); slot++) {
                        ItemStack stack = resolution.adapter().handler().getStackInSlot(slot).copy();
                        if (stack.isEmpty()) continue;
                        // Específico NeoForge 1.21.11 (mappings Parchment): Item.builtInRegistryHolder().key().identifier().
                        String ns = stack.getItem().builtInRegistryHolder().key().identifier().getNamespace();
                        String display = ns == null ? null : modDisplayByNamespace.get(ns);
                        if (StorageSearch.matchesMod(ns, display, modTerm)) {
                            results.add(new SearchEntry(connection, slot, stack,
                                    resolution.adapter().handler().getSlotLimit(slot)));
                        }
                    }
                }
            }
            sections.add(new ServerSection(null, ConnectionStatus.AVAILABLE,
                    Component.translatable("screen.simplestoragemanager.search_results"),
                    results.size(), List.of(), List.of(), results));
        } else {
            List<SearchEntry> results = new ArrayList<>();
            for (TerminalConnection connection : connections) {
                InventoryAdapter.Resolution resolution = resolve(menu, connection);
                statuses.put(connection, resolution.status());
                if (resolution.status() != ConnectionStatus.AVAILABLE || resolution.adapter() == null) continue;
                for (int slot = 0; slot < resolution.adapter().getSlots(); slot++) {
                    ItemStack stack = resolution.adapter().handler().getStackInSlot(slot).copy();
                    if (!stack.isEmpty() && StorageSearch.matches(stack.getHoverName().getString(), search)) {
                        results.add(new SearchEntry(connection, slot, stack,
                                resolution.adapter().handler().getSlotLimit(slot)));
                    }
                }
            }
            sections.add(new ServerSection(null, ConnectionStatus.AVAILABLE,
                    Component.translatable("screen.simplestoragemanager.search_results"),
                    results.size(), List.of(), List.of(), results));

            // Abaixo dos resultados de itens, aparecem as seÃ§Ãµes inteiras cujo nome
            // (customizado ou nome do bloco) corresponde Ã  pesquisa (parcial, sem diferenciar
            // maiÃºsculas de minÃºsculas). Cada seÃ§Ã£o listada mostra todo o seu inventÃ¡rio.
            for (TerminalConnection connection : connections) {
                InventoryAdapter.Resolution resolution = resolve(menu, connection);
                statuses.put(connection, resolution.status());
                if (resolution.status() != ConnectionStatus.AVAILABLE || resolution.adapter() == null) continue;
                Component fallback = resolution.adapter().displayName();
                Component label = effectiveLabel(menu, connection, fallback);
                if (!StorageSearch.matches(label.getString(), search)) continue;
                sections.add(new ServerSection(connection, resolution.status(), label,
                        resolution.adapter().getSlots(),
                        snapshotSlots(menu, resolution.adapter()), snapshotSlotLimits(menu, resolution.adapter()), List.of()));
            }
        }
        menu.serverSections = List.copyOf(sections);
        menu.connectionStatuses = new HashMap<>(statuses);
        sendView(menu, player, operationResult);
    }

    static void tickConnectionAvailability(StorageManagerGUIMenu menu) {
        boolean closed = menu.closed;
        Map<TerminalConnection, ConnectionStatus> connectionStatuses = menu.connectionStatuses;
        final Player entity = menu.entity;
        int passiveCheckTicks = menu.passiveCheckTicks;
        UUID terminalId = menu.terminalId;
        final Level world = menu.world;
if (closed || world.isClientSide() || !(entity instanceof ServerPlayer player)) return;
        if (++passiveCheckTicks < 20) return;
        menu.passiveCheckTicks = 0;
        UUID id = menu.terminalId();
        if (id == null) return;
        TerminalSavedData data = TerminalSavedData.get(player.level());
        List<TerminalConnection> original = data.connections(id);
        List<TerminalConnection> connections = validateConnections(menu, data, id);
        if (!original.equals(connections)) {
            refreshServerView(menu);
            return;
        }
        if (!connectionStatuses.keySet().equals(new java.util.HashSet<>(connections))) {
            refreshServerView(menu);
            return;
        }
        for (TerminalConnection connection : connections) {
            verifyConnection(menu, connection, false);
        }
    }

    static List<TerminalConnection> validateConnections(StorageManagerGUIMenu menu, TerminalSavedData data, UUID id) {
List<TerminalConnection> original = data.connections(id);
        List<TerminalConnection> updated = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (TerminalConnection connection : original) {
            if (connection.brokenConnectionExpired(now)) {
                continue;
            }
            ConnectionStatus availability = basicAvailabilityStatus(menu, connection);
            if (availability != null) {
                updated.add(connection);
                continue;
            }
            if (isReplacement(menu, connection)) {
                data.addNotice(id, connection.dimension(), firstBrokenOrAnchor(menu, connection),
                        updated.size(), connection.lastSlotCount());
                continue;
            }
            TerminalConnection current = connection;
            ServerLevel target = targetLevel(menu, connection);
            if (!current.broken() && target != null) {
                for (BlockPos member : connection.members()) {
                    if (InventoryAdapter.isChunkLoaded(target, member)
                            && !TerminalSavedData.matchesCurrentBlock(target, connection, member)) {
                        current = current.withoutMember(member);
                        if (current == null) break;
                    }
                }
                if (current == null) {
                    data.addNotice(id, connection.dimension(), connection.pos(),
                            updated.size(), connection.lastSlotCount());
                    continue;
                }
                if (!current.equals(connection)) {
                    boolean retainedIdentity = false;
                    for (TerminalConnection rebuilt : MultiblockDiscovery.rediscover(target, current)) {
                        if (!retainedIdentity) {
                            rebuilt = rebuilt.withPersistentIdentity(current);
                            retainedIdentity = true;
                        }
                        InventoryAdapter.Resolution resolution = resolve(menu, rebuilt);
                        if (resolution.status() == ConnectionStatus.AVAILABLE && resolution.adapter() != null) {
                            rebuilt = rebuilt.withSlotCount(resolution.adapter().getSlots());
                        }
                        updated.add(rebuilt);
                    }
                    continue;
                }
            }
            if (target != null) {
                for (net.minecraft.core.BlockPos member : connection.members()) {
                    if (InventoryAdapter.isChunkLoaded(target, member)
                            && !InventoryAdapter.hasStorage(target, member, connection.side(), connection)) {
                        current = current.withUnconfirmedMissingMember(member);
                    }
                }
            }
            if (!current.broken() && target != null) {
                List<TerminalConnection> recalculated = MultiblockDiscovery.rediscover(target, current);
                boolean retainedIdentity = false;
                for (TerminalConnection rebuilt : recalculated) {
                    if (!retainedIdentity) {
                        rebuilt = rebuilt.withPersistentIdentity(current);
                        retainedIdentity = true;
                    }
                    InventoryAdapter.Resolution resolution = resolve(menu, rebuilt);
                    if (resolution.status() == ConnectionStatus.AVAILABLE && resolution.adapter() != null) {
                        rebuilt = rebuilt.withSlotCount(resolution.adapter().getSlots());
                    }
                    updated.add(rebuilt);
                }
            } else {
                InventoryAdapter.Resolution resolution = resolve(menu, current);
                if (resolution.status() == ConnectionStatus.AVAILABLE && resolution.adapter() != null) {
                    current = current.withSlotCount(resolution.adapter().getSlots());
                }
                updated.add(current);
            }
        }
        if (!original.equals(updated)) data.putConnections(id, updated);
        return updated;
    }

    static BlockPos firstBrokenOrAnchor(StorageManagerGUIMenu menu, TerminalConnection connection) {
return connection.brokenMembers().stream().findFirst().orElse(connection.pos());
    }

    static boolean isReplacement(StorageManagerGUIMenu menu, TerminalConnection connection) {
if (!connection.broken()) return false;
        ServerLevel target = targetLevel(menu, connection);
        if (target == null) return false;
        for (net.minecraft.core.BlockPos broken : connection.brokenMembers()) {
            if (InventoryAdapter.isChunkLoaded(target, broken)
                    && InventoryAdapter.hasStorage(target, broken, connection.side(), connection)) {
                return true;
            }
        }
        return false;
    }

    static ServerLevel targetLevel(StorageManagerGUIMenu menu, TerminalConnection connection) {
        final Player entity = menu.entity;
return entity.level().getServer() == null ? null : entity.level().getServer().getLevel(connection.dimension());
    }

    static InventoryAdapter.Resolution resolve(StorageManagerGUIMenu menu, TerminalConnection connection) {
        final Player entity = menu.entity;
        UUID terminalId = menu.terminalId;
ConnectionStatus availability = basicAvailabilityStatus(menu, connection);
        if (availability != null) {
            return new InventoryAdapter.Resolution(availability, null);
        }
        ServerLevel target = targetLevel(menu, connection);
        if (target == null) return new InventoryAdapter.Resolution(ConnectionStatus.DIMENSION_MISSING, null);
        InventoryAdapter.Resolution resolution = InventoryAdapter.resolve(target, connection, entity, AccessRule.ALWAYS);
        if (resolution.adapter() != null && resolution.adapter().implementationKind()
                != connection.implementationKind()) {
            UUID id = menu.terminalId();
            if (id != null) {
                TerminalSavedData data = TerminalSavedData.get(target);
                List<TerminalConnection> connections = new ArrayList<>(data.connections(id));
                for (int i = 0; i < connections.size(); i++) {
                    if (connections.get(i).connectionId().equals(connection.connectionId())) {
                        if (connections.get(i).implementationKind()
                                != resolution.adapter().implementationKind()) {
                            connections.set(i, connections.get(i).withImplementationKind(
                                    resolution.adapter().implementationKind()));
                            data.putConnections(id, connections);
                        }
                        break;
                    }
                }
            }
        }
        return resolution;
    }

    static ConnectionStatus basicAvailabilityStatus(StorageManagerGUIMenu menu, TerminalConnection connection) {
        final Player entity = menu.entity;
int level = menu.getEffectiveUpgradeLevel();
        Set<String> selected = level == UpgradeSlotRules.LEVEL_2
                ? new java.util.HashSet<>(menu.selectedDimensions()) : Set.of();
        if (!UpgradeAccessRules.allowsDimension(level, entity.level().dimension().identifier().toString(),
                connection.dimension().identifier().toString(), selected)) {
            return ConnectionStatus.DIMENSION_MISSING;
        }
        if (!UpgradeAccessRules.isWithinRange(level, entity.getX(), entity.getY(), entity.getZ(),
                connection.pos().getX(), connection.pos().getY(), connection.pos().getZ())) {
            return ConnectionStatus.BASIC_UNAVAILABLE;
        }
        ServerLevel target = targetLevel(menu, connection);
        if (target == null) return ConnectionStatus.DIMENSION_MISSING;
        if (!InventoryAdapter.isChunkLoaded(target, connection.pos())) {
            return ConnectionStatus.CHUNK_UNLOADED;
        }
        return null;
    }

    static InventoryAdapter.Resolution verifyConnection(StorageManagerGUIMenu menu, TerminalConnection connection, boolean active) {
        Map<TerminalConnection, ConnectionStatus> connectionStatuses = menu.connectionStatuses;
        int passiveCheckTicks = menu.passiveCheckTicks;
if (active) menu.passiveCheckTicks = 0;
        InventoryAdapter.Resolution resolution = resolve(menu, connection);
        ConnectionStatus previous = connectionStatuses.get(connection);
        if (previous != resolution.status()) {
            connectionStatuses.put(connection, resolution.status());
            updateServerSection(menu, connection, resolution);
            sendConnectionStatusUpdate(menu, connection, resolution);
        }
        return resolution;
    }

    static void updateServerSection(StorageManagerGUIMenu menu, TerminalConnection connection, InventoryAdapter.Resolution resolution) {
        String search = menu.search;
        List<ServerSection> serverSections = menu.serverSections;
if (!search.isBlank()) return;
        List<ServerSection> updated = new ArrayList<>(serverSections);
        for (int section = 0; section < updated.size(); section++) {
            ServerSection current = updated.get(section);
            if (connection.equals(current.connection())) {
                int slotCount = resolution.adapter() == null
                        ? current.slotCount() : resolution.adapter().getSlots();
                Component fallback = resolution.adapter() == null
                        ? Component.literal(ComponentText.statusLabel(resolution.status()))
                        : resolution.adapter().displayName();
                updated.set(section, new ServerSection(connection, resolution.status(),
                        effectiveLabel(menu, connection, fallback), slotCount,
                        snapshotSlots(menu, resolution.adapter()), snapshotSlotLimits(menu, resolution.adapter()), List.of()));
                break;
            }
        }
        menu.serverSections = List.copyOf(updated);
    }

    static List<ItemStack> snapshotSlots(StorageManagerGUIMenu menu, InventoryAdapter adapter) {
if (adapter == null) return List.of();
        List<ItemStack> contents = new ArrayList<>(adapter.getSlots());
        for (int slot = 0; slot < adapter.getSlots(); slot++) {
            contents.add(adapter.handler().getStackInSlot(slot).copy());
        }
        return List.copyOf(contents);
    }

    static List<Integer> snapshotSlotLimits(StorageManagerGUIMenu menu, InventoryAdapter adapter) {
if (adapter == null) return List.of();
        List<Integer> limits = new ArrayList<>(adapter.getSlots());
        for (int slot = 0; slot < adapter.getSlots(); slot++) {
            limits.add(Math.max(0, adapter.handler().getSlotLimit(slot)));
        }
        return List.copyOf(limits);
    }

    static List<TerminalViewPayload.VisibleSlot> visibleSlotsForSection(StorageManagerGUIMenu menu, int targetSection) {
        List<ServerSection> serverSections = menu.serverSections;
if (targetSection < 0 || targetSection >= serverSections.size()) return List.of();
        ServerSection section = serverSections.get(targetSection);
        List<TerminalViewPayload.VisibleSlot> visible = new ArrayList<>(section.slotCount());
        for (int slot = 0; slot < section.slotCount(); slot++) {
            ItemStack stack = section.stackAt(slot);
            TerminalConnection connection = section.searchResults().isEmpty()
                    ? section.connection() : section.searchResults().get(slot).connection();
            int storageSlot = section.searchResults().isEmpty()
                    ? slot : section.searchResults().get(slot).slot();
            visible.add(new TerminalViewPayload.VisibleSlot(targetSection, slot, stack.copy(),
                    section.slotLimitAt(slot, stack),
                    connection == null ? null : connection.connectionId(), storageSlot));
        }
        return visible;
    }

    static void sendView(StorageManagerGUIMenu menu, ServerPlayer player, boolean operationResult) {
        boolean big = menu.big;
        long lastOperationSequence = menu.lastOperationSequence;
        int scrollOffset = menu.scrollOffset;
        String search = menu.search;
        UUID terminalId = menu.terminalId;
TerminalScreenLayout.Variant layout = big ? TerminalScreenLayout.BIG : TerminalScreenLayout.SMALL;
        List<TerminalSavedData.Notice> savedNotices = search.isBlank()
                ? TerminalSavedData.get(player.level()).notices(terminalId) : List.of();
        List<LayoutEntry> entries = layoutEntries(menu, savedNotices);
        int contentHeight = contentHeight(menu, entries);
        int maxScroll = TerminalScreenLayout.scrollRange(layout, contentHeight);
        menu.scrollOffset = Math.min(scrollOffset, maxScroll);
        int cursor = layout.contentArea().top() + 2 - scrollOffset;
        List<TerminalViewPayload.Section> sections = new ArrayList<>();
        List<TerminalViewPayload.VisibleSlot> visible = new ArrayList<>();
        List<TerminalViewPayload.Notice> noticePayload = new ArrayList<>();
        for (LayoutEntry entry : entries) {
            if (entry.notice() != null) {
                TerminalSavedData.Notice notice = entry.notice();
                noticePayload.add(new TerminalViewPayload.Notice(notice.dimension().identifier().toString(), notice.pos(),
                        notice.sectionIndex(), notice.slotCount()));
                cursor += sectionHeight(menu, notice.slotCount());
                continue;
            }
            int index = entry.sectionIndex();
            ServerSection section = entry.section();
            int rows = Math.max(1, (section.slotCount() + 8) / 9);
            int slotY = cursor + SECTION_LABEL_HEIGHT;
            TerminalConnection sectionConnection = section.connection();
            InventoryFilterLogic.FilterConfig filterConfig = sectionConnection == null
                    ? null : TerminalSavedData.get(player.level()).getFilterConfig(sectionConnection.connectionId());
            List<ItemStack> filterItems = filterConfig == null ? List.of() : filterConfig.items();
            int filterMode = filterConfig == null ? 0
                    : filterConfig.mode() == InventoryFilterLogic.FilterMode.ALLOW ? 0 : 1;
            sections.add(new TerminalViewPayload.Section(label(menu, section), coordinate(menu, section.connection()),
                    section.status().ordinal(), section.slotCount(), filterItems, filterMode,
                    section.connection() == null));
            for (int slot = 0; slot < section.slotCount(); slot++) {
                ItemStack stack = section.stackAt(slot);
                TerminalConnection connection = section.searchResults().isEmpty()
                        ? section.connection() : section.searchResults().get(slot).connection();
                int storageSlot = section.searchResults().isEmpty()
                        ? slot : section.searchResults().get(slot).slot();
                visible.add(new TerminalViewPayload.VisibleSlot(index, slot, stack.copy(),
                        section.slotLimitAt(slot, stack),
                        connection == null ? null : connection.connectionId(), storageSlot));
            }
            cursor = slotY + rows * SLOT_SIZE + 2 + 4;
        }
        boolean locked = TerminalSavedData.get(player.level()).isLocked(terminalId);
        List<TerminalViewPayload.PlayerSlot> playerSlots = operationResult
                ? menu.slots.stream().map(slot -> new TerminalViewPayload.PlayerSlot(slot.index, slot.getItem()))
                .toList()
                : List.of();
        boolean advanced = Boolean.TRUE.equals(menu.terminalStack().get(TerminalDataComponents.TERMINAL_ADVANCED.get()));
        player.connection.send(new TerminalViewPayload(big, scrollOffset, maxScroll, sections, visible,
                noticePayload, locked, originTargetsForView(menu, player), lastOperationSequence, playerSlots,
                menu.canUseConnectedInventories(player, false), advanced, menu.ownerDisplayName(player)));
    }

    static List<TerminalViewPayload.OriginTarget> originTargetsForView(StorageManagerGUIMenu menu, ServerPlayer player) {
        String search = menu.search;
        List<ServerSection> serverSections = menu.serverSections;
        UUID terminalId = menu.terminalId;
if (!menu.inventoryLockEnabled(player)) return List.of();
        UUID id = menu.terminalId();
        if (id == null) return List.of();
        List<TerminalViewPayload.OriginTarget> targets = new ArrayList<>();
        for (TerminalOriginMemory.OriginRecord record : TerminalOriginMemory.records(player, id)) {
            // A busca pode exibir a seção sintética de resultados e, logo abaixo, as seções
            // inteiras cujo nome corresponde ao termo digitado. A origem pode aparecer em mais de
            // uma seção ao mesmo tempo, então um alvo é enviado para cada seção que a exibe:
            // nas seções inteiras o slot exibido é o slot real; nos resultados de busca o slot
            // exibido é o índice dentro de searchResults.
            boolean mapped = false;
            for (int section = 0; section < serverSections.size(); section++) {
                ServerSection candidate = serverSections.get(section);
                if (candidate.searchResults().isEmpty()) {
                    if (menu.sameOriginConnection(candidate.connection(), record.connection())
                            && record.slot() >= 0 && record.slot() < candidate.slotCount()) {
                        targets.add(new TerminalViewPayload.OriginTarget(section, record.slot(),
                                record.item(), record.remaining(), candidate.slotLimitAt(record.slot(), record.item())));
                        mapped = true;
                    }
                } else {
                    List<SearchEntry> results = candidate.searchResults();
                    for (int slot = 0; slot < results.size(); slot++) {
                        SearchEntry entry = results.get(slot);
                        if (menu.sameOriginConnection(entry.connection(), record.connection())
                                && entry.slot() == record.slot()) {
                            targets.add(new TerminalViewPayload.OriginTarget(section, slot,
                                    record.item(), record.remaining(), entry.slotLimit()));
                            mapped = true;
                            break;
                        }
                    }
                }
            }
            if (!mapped) targets.add(new TerminalViewPayload.OriginTarget(-1, -1,
                    record.item(), record.remaining(), 0));
        }
        return List.copyOf(targets);
    }

    static List<LayoutEntry> layoutEntries(StorageManagerGUIMenu menu, List<TerminalSavedData.Notice> notices) {
        List<ServerSection> serverSections = menu.serverSections;
List<TerminalSavedData.Notice> sorted = new ArrayList<>(notices);
        sorted.sort(Comparator.comparingInt(TerminalSavedData.Notice::sectionIndex));
        List<LayoutEntry> entries = new ArrayList<>();
        int noticeIndex = 0;
        for (int sectionIndex = 0; sectionIndex < serverSections.size(); sectionIndex++) {
            while (noticeIndex < sorted.size() && sorted.get(noticeIndex).sectionIndex() <= sectionIndex) {
                entries.add(LayoutEntry.notice(sorted.get(noticeIndex)));
                noticeIndex++;
            }
            entries.add(LayoutEntry.section(sectionIndex, serverSections.get(sectionIndex)));
        }
        while (noticeIndex < sorted.size()) {
            entries.add(LayoutEntry.notice(sorted.get(noticeIndex++)));
        }
        return entries;
    }

    static int contentHeight(StorageManagerGUIMenu menu, List<LayoutEntry> entries) {
int cursor = 2;
        for (LayoutEntry entry : entries) {
            cursor += sectionHeight(menu, entry.notice() == null ? entry.section().slotCount() : entry.notice().slotCount());
        }
        return cursor;
    }

    static int sectionHeight(StorageManagerGUIMenu menu, int slotCount) {
int rows = Math.max(1, (slotCount + 8) / 9);
        return SECTION_LABEL_HEIGHT + rows * SLOT_SIZE + 2 + SECTION_GAP;
    }

    static Component label(StorageManagerGUIMenu menu, ServerSection section) {
return effectiveLabel(menu, section.connection(), section.label());
    }

    static Component effectiveLabel(StorageManagerGUIMenu menu, TerminalConnection connection, Component fallback) {
        final Player entity = menu.entity;
if (connection == null) return fallback;
        ServerLevel serverLevel = entity.level().getServer() == null ? null : entity.level().getServer().getLevel(entity.level().dimension());
        String customName = TerminalSavedData.get(serverLevel).customName(connection.connectionId());
        if (customName != null && !customName.isBlank()) {
            return Component.literal(customName);
        }
        return fallback;
    }

    static String coordinate(StorageManagerGUIMenu menu, TerminalConnection connection) {
if (connection == null) return "";
        return "(" + connection.pos().getX() + ", " + connection.pos().getY() + ", " + connection.pos().getZ() + ")";
    }


    static void sendConnectionStatusUpdate(StorageManagerGUIMenu menu, TerminalConnection connection, InventoryAdapter.Resolution resolution) {
        final Player entity = menu.entity;
        if (!(entity instanceof ServerPlayer player)) return;
        String search = menu.search;
        List<ServerSection> serverSections = menu.serverSections;
        int sectionIndex = -1;
        if (search.isBlank()) {
            for (int section = 0; section < serverSections.size(); section++) {
                if (connection.equals(serverSections.get(section).connection())) { sectionIndex = section; break; }
            }
        }
        Component fallback = resolution.adapter() == null
                ? Component.literal(ComponentText.statusLabel(resolution.status()))
                : resolution.adapter().displayName();
        Component label = effectiveLabel(menu, connection, fallback);
        List<TerminalViewPayload.VisibleSlot> visibleSlots = sectionIndex < 0 ? List.of() : visibleSlotsForSection(menu, sectionIndex);
        boolean refreshView = !search.isBlank();
        player.connection.send(new TerminalConnectionStatusPayload(sectionIndex, resolution.status().ordinal(), label, visibleSlots, refreshView));
    }
}