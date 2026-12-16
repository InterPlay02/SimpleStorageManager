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
final class MenuOrganizationLogic {
    private MenuOrganizationLogic() { }

    static void handleRename(StorageManagerGUIMenu menu, ServerPlayer player, TerminalRenamePayload payload) {
        String search = menu.search;
        List<ServerSection> serverSections = menu.serverSections;
        final Level world = menu.world;
if (world.isClientSide() || !menu.stillValid(player)) return;
        if (!search.isBlank()) return;
        if (!menu.canUseConnectedInventories(player, true)) return;
        int targetSection = payload.section();
        if (targetSection < 0 || targetSection >= serverSections.size()) return;
        ServerSection section = serverSections.get(targetSection);
        if (section.connection() == null) return;
        TerminalSavedData.get(player.level()).putCustomName(
                section.connection().connectionId(), payload.name());
        MenuConnectionLogic.refreshServerView(menu);
        broadcastRenameToTerminalViewers(menu, player);
    }

    static void handleFilterSave(StorageManagerGUIMenu menu, ServerPlayer player, TerminalFilterSavePayload payload) {
        String search = menu.search;
        List<ServerSection> serverSections = menu.serverSections;
        final Level world = menu.world;
if (world.isClientSide() || !menu.stillValid(player)) return;
        if (!search.isBlank()) return;
        if (!menu.canUseConnectedInventories(player, true)) return;
        int targetSection = payload.section();
        if (targetSection < 0 || targetSection >= serverSections.size()) return;
        ServerSection section = serverSections.get(targetSection);
        if (section.connection() == null) return;
        UUID connectionId = section.connection().connectionId();
        InventoryFilterLogic.FilterMode mode = payload.isAllow()
                ? InventoryFilterLogic.FilterMode.ALLOW : InventoryFilterLogic.FilterMode.DENY;
        List<ItemStack> items = payload.items().stream()
                .map(ItemStack::copy)
                .filter(stack -> !stack.isEmpty())
                .toList();
        TerminalSavedData.get(player.level()).putFilterConfig(connectionId,
                new InventoryFilterLogic.FilterConfig(items, mode));
        MenuConnectionLogic.refreshServerView(menu);
        broadcastFilterToTerminalViewers(menu, player, connectionId);
    }

    static void handleOrganize(StorageManagerGUIMenu menu, ServerPlayer player, int section, int option) {
        List<ServerSection> serverSections = menu.serverSections;
        final Level world = menu.world;
if (world.isClientSide() || !menu.stillValid(player)) return;
        if (!menu.canUseConnectedInventories(player, true)) return;
        if (section < 0 || section >= serverSections.size()) return;
        ServerSection serverSection = serverSections.get(section);
        TerminalConnection connection = serverSection.connection();
        if (connection == null) return;
        InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, connection, true);
        if (resolution.status() != ConnectionStatus.AVAILABLE || resolution.adapter() == null) return;
        IItemHandler handler = resolution.adapter().handler();

        UUID connectionId = connection.connectionId();
        InventoryOrganizerLogic.OrganizeConfig config = TerminalSavedData
                .get(player.level()).getOrganizeConfig(connectionId);
        // Update the selected option to whatever the client currently has chosen in the dropdown.
        InventoryOrganizerLogic.OrganizeOption selected;
        try {
            selected = InventoryOrganizerLogic.OrganizeOption.values()[option];
        } catch (Exception ignored) {
            selected = InventoryOrganizerLogic.OrganizeOption.NAME;
        }
        config = new InventoryOrganizerLogic.OrganizeConfig(selected, config.ascending(), config.organized());

        boolean changed;
        if (!config.organized()) {
            // First time for this inventory: use the default direction for the selected mode.
            InventoryOrganizerLogic.OrganizeConfig defaultConfig = InventoryOrganizerLogic
                    .defaultConfig(config.option());
            changed = InventoryOrganizerLogic.organize(handler, defaultConfig);
            config = new InventoryOrganizerLogic.OrganizeConfig(config.option(),
                    defaultConfig.ascending(), true);
        } else {
            // Subsequent clicks: alternate the direction.
            InventoryOrganizerLogic.OrganizeConfig toggled = InventoryOrganizerLogic
                    .toggleDirection(config);
            changed = InventoryOrganizerLogic.organize(handler, toggled);
            config = toggled;
        }

        // Always persist the updated config (organized flag and/or direction) so the next click
        // continues the alternation from the current state, even when nothing physically moved.
        TerminalSavedData.get(player.level()).putOrganizeConfig(connectionId, config);
        if (changed) {
            MenuConnectionLogic.refreshServerView(menu);
            broadcastOrganizeToTerminalViewers(menu, player, connectionId);
        }
    }

    static void broadcastOrganizeToTerminalViewers(StorageManagerGUIMenu menu, ServerPlayer requester, UUID connectionId) {
        UUID terminalId = menu.terminalId;
UUID id = terminalId;
        if (id == null) return;
        ServerLevel level = requester.level();
        List<ServerPlayer> players = level.getServer().getPlayerList().getPlayers();
        List<ServerPlayer> viewers = new ArrayList<>();
        for (ServerPlayer candidate : players) {
            if (candidate.containerMenu instanceof StorageManagerGUIMenu viewerMenu
                    && id.equals(viewerMenu.terminalId())) {
                viewers.add(candidate);
            }
        }
        for (ServerPlayer viewer : viewers) {
            if (viewer.containerMenu instanceof StorageManagerGUIMenu viewerMenu) {
                viewerMenu.refreshServerView();
            }
        }
    }

    static void broadcastFilterToTerminalViewers(StorageManagerGUIMenu menu, ServerPlayer requester, UUID connectionId) {
        UUID terminalId = menu.terminalId;
UUID id = terminalId;
        if (id == null) return;
        ServerLevel level = requester.level();
        List<ServerPlayer> players = level.getServer().getPlayerList().getPlayers();
        List<ServerPlayer> viewers = new ArrayList<>();
        for (ServerPlayer candidate : players) {
            if (candidate.containerMenu instanceof StorageManagerGUIMenu viewerMenu
                    && id.equals(viewerMenu.terminalId())) {
                viewers.add(candidate);
            }
        }
        for (ServerPlayer viewer : viewers) {
            if (viewer.containerMenu instanceof StorageManagerGUIMenu viewerMenu) {
                viewerMenu.refreshServerView();
            }
        }
    }

    static void broadcastRenameToTerminalViewers(StorageManagerGUIMenu menu, ServerPlayer requester) {
        UUID terminalId = menu.terminalId;
UUID id = terminalId;
        if (id == null) return;
        ServerLevel level = requester.level();
        List<ServerPlayer> players = level.getServer().getPlayerList().getPlayers();
        List<ServerPlayer> viewers = new ArrayList<>();
        for (ServerPlayer candidate : players) {
            if (candidate.containerMenu instanceof StorageManagerGUIMenu viewerMenu
                    && id.equals(viewerMenu.terminalId())) {
                viewers.add(candidate);
            }
        }
        for (ServerPlayer viewer : viewers) {
            if (viewer.containerMenu instanceof StorageManagerGUIMenu viewerMenu) {
                viewerMenu.refreshServerView();
            }
        }
    }

    static void dismissNotice(StorageManagerGUIMenu menu, ServerPlayer player, TerminalNoticeDismissPayload payload) {
        UUID terminalId = menu.terminalId;
UUID id = menu.terminalId();
        if (id == null) return;
        ResourceKeyParser.dismiss(TerminalSavedData.get(player.level()), id, payload);
        MenuConnectionLogic.refreshServerView(menu);
    }

}

