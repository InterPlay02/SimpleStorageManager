package net.interplay.simplestoragemanager.world.inventory;

import net.minecraft.ResourceLocationException;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;

import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.access.InventoryAdapter;
import net.interplay.simplestoragemanager.data.TerminalConnection;
import net.interplay.simplestoragemanager.logic.InventoryFilterLogic;
import net.interplay.simplestoragemanager.logic.InventoryOrganizerLogic;
import net.interplay.simplestoragemanager.network.TerminalFilterSavePayload;
import net.interplay.simplestoragemanager.network.TerminalNoticeDismissPayload;
import net.interplay.simplestoragemanager.network.TerminalRenamePayload;
import net.interplay.simplestoragemanager.world.TerminalSavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Terminal renaming, filter editing, organization and notice dismissal. */
final class MenuOrganizationLogic {
    private MenuOrganizationLogic() {
    }

    static void handleRename(StorageManagerGUIMenu menu, ServerPlayer player, TerminalRenamePayload payload) {
        if (menu.world.isClientSide || !menu.stillValid(player)) return;
        if (!menu.search.isBlank()) return;
        if (!menu.canUseConnectedInventories(player, true)) return;
        int targetSection = payload.section();
        if (targetSection < 0 || targetSection >= menu.serverSections.size()) return;
        StorageManagerGUIMenu.ServerSection section = menu.serverSections.get(targetSection);
        if (section.connection() == null) return;
        TerminalSavedData.get(player.serverLevel()).putCustomName(
                section.connection().connectionId(), payload.name());
        MenuConnectionLogic.refreshServerView(menu, false);
        broadcastRenameToTerminalViewers(menu, player);
    }

    static void handleFilterSave(StorageManagerGUIMenu menu, ServerPlayer player, TerminalFilterSavePayload payload) {
        if (menu.world.isClientSide || !menu.stillValid(player)) return;
        if (!menu.search.isBlank()) return;
        if (!menu.canUseConnectedInventories(player, true)) return;
        int targetSection = payload.section();
        if (targetSection < 0 || targetSection >= menu.serverSections.size()) return;
        StorageManagerGUIMenu.ServerSection section = menu.serverSections.get(targetSection);
        if (section.connection() == null) return;
        UUID connectionId = section.connection().connectionId();
        InventoryFilterLogic.FilterMode mode = payload.isAllow()
                ? InventoryFilterLogic.FilterMode.ALLOW : InventoryFilterLogic.FilterMode.DENY;
        List<ItemStack> items = payload.items().stream()
                .map(ItemStack::copy)
                .filter(stack -> !stack.isEmpty())
                .toList();
        TerminalSavedData.get(player.serverLevel()).putFilterConfig(connectionId,
                new InventoryFilterLogic.FilterConfig(items, mode));
        MenuConnectionLogic.refreshServerView(menu, false);
        broadcastFilterToTerminalViewers(menu, player, connectionId);
    }

    static void handleOrganize(StorageManagerGUIMenu menu, ServerPlayer player, int section, int option) {
        if (menu.world.isClientSide || !menu.stillValid(player)) return;
        if (!menu.canUseConnectedInventories(player, true)) return;
        if (section < 0 || section >= menu.serverSections.size()) return;
        StorageManagerGUIMenu.ServerSection serverSection = menu.serverSections.get(section);
        TerminalConnection connection = serverSection.connection();
        if (connection == null) return;
        InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, connection, true);
        if (resolution.status() != ConnectionStatus.AVAILABLE || resolution.adapter() == null) return;
        IItemHandler handler = resolution.adapter().handler();

        UUID connectionId = connection.connectionId();
        InventoryOrganizerLogic.OrganizeConfig config = TerminalSavedData
                .get(player.serverLevel()).getOrganizeConfig(connectionId);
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
        TerminalSavedData.get(player.serverLevel()).putOrganizeConfig(connectionId, config);
        if (changed) {
            MenuConnectionLogic.refreshServerView(menu, false);
            broadcastOrganizeToTerminalViewers(menu, player, connectionId);
        }
    }

    static void dismissNotice(StorageManagerGUIMenu menu, ServerPlayer player,
                              TerminalNoticeDismissPayload payload) {
        UUID id = menu.terminalId();
        if (id == null) return;
        TerminalSavedData data = TerminalSavedData.get(player.serverLevel());
        try {
            ResourceLocation dimension = new ResourceLocation(payload.dimension());
            data.dismissNotice(id, ResourceKey.create(Registries.DIMENSION, dimension), payload.pos());
        } catch (ResourceLocationException ignored) {
            return;
        }
        MenuConnectionLogic.refreshServerView(menu, false);
    }

    private static void broadcastOrganizeToTerminalViewers(StorageManagerGUIMenu menu,
                                                           ServerPlayer requester, UUID connectionId) {
        UUID id = menu.terminalId;
        if (id == null) return;
        ServerLevel level = requester.serverLevel();
        List<ServerPlayer> players = level.getServer().getPlayerList().getPlayers();
        List<ServerPlayer> viewers = new ArrayList<>();
        for (ServerPlayer candidate : players) {
            if (candidate.containerMenu instanceof StorageManagerGUIMenu other
                    && id.equals(other.terminalId())) {
                viewers.add(candidate);
            }
        }
        for (ServerPlayer viewer : viewers) {
            if (viewer.containerMenu instanceof StorageManagerGUIMenu viewerMenu) {
                viewerMenu.refreshServerView();
            }
        }
    }

    private static void broadcastFilterToTerminalViewers(StorageManagerGUIMenu menu,
                                                         ServerPlayer requester, UUID connectionId) {
        UUID id = menu.terminalId;
        if (id == null) return;
        ServerLevel level = requester.serverLevel();
        List<ServerPlayer> players = level.getServer().getPlayerList().getPlayers();
        List<ServerPlayer> viewers = new ArrayList<>();
        for (ServerPlayer candidate : players) {
            if (candidate.containerMenu instanceof StorageManagerGUIMenu other
                    && id.equals(other.terminalId())) {
                viewers.add(candidate);
            }
        }
        for (ServerPlayer viewer : viewers) {
            if (viewer.containerMenu instanceof StorageManagerGUIMenu viewerMenu) {
                viewerMenu.refreshServerView();
            }
        }
    }

    private static void broadcastRenameToTerminalViewers(StorageManagerGUIMenu menu, ServerPlayer requester) {
        UUID id = menu.terminalId;
        if (id == null) return;
        ServerLevel level = requester.serverLevel();
        List<ServerPlayer> players = level.getServer().getPlayerList().getPlayers();
        List<ServerPlayer> viewers = new ArrayList<>();
        for (ServerPlayer candidate : players) {
            if (candidate.containerMenu instanceof StorageManagerGUIMenu other
                    && id.equals(other.terminalId())) {
                viewers.add(candidate);
            }
        }
        for (ServerPlayer viewer : viewers) {
            if (viewer.containerMenu instanceof StorageManagerGUIMenu viewerMenu) {
                viewerMenu.refreshServerView();
            }
        }
    }
}
