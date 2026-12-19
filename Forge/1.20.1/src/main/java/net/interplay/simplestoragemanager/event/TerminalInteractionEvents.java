package net.interplay.simplestoragemanager.event;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.access.AccessRule;
import net.interplay.simplestoragemanager.access.InventoryAdapter;
import net.interplay.simplestoragemanager.access.MultiblockDiscovery;
import net.interplay.simplestoragemanager.config.SimplestoragemanagerConfig;
import net.interplay.simplestoragemanager.data.TerminalConnection;
import net.interplay.simplestoragemanager.data.TerminalDataComponents;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModMenus;
import net.interplay.simplestoragemanager.logic.TerminalOwnershipRules;
import net.interplay.simplestoragemanager.network.DimensionalUpgradeOpenPayload;
import net.interplay.simplestoragemanager.network.ModMessages;
import net.interplay.simplestoragemanager.world.TerminalSavedData;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;
import net.interplay.simplestoragemanager.entity.PinnedTerminalEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** Handles terminal use, inventory connection toggles and block-break tracking. */
@EventBusSubscriber(modid = SimplestoragemanagerMod.MODID, bus = EventBusSubscriber.Bus.FORGE)
public final class TerminalInteractionEvents {
    private TerminalInteractionEvents() { }

    /** Prevents a single click from opening the terminal more than once. */
    private static final WeakHashMap<ServerPlayer, Long> LAST_OPEN_TICK = new WeakHashMap<>();

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (stack.is(SimplestoragemanagerModItems.DIMENSIONAL_INFINITY_UPGRADE.get())) {
            if (InventoryAdapter.itemHandlerAt(event.getLevel(), event.getPos(), event.getFace()) != null) {
                return;
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (!event.getLevel().isClientSide && event.getEntity() instanceof ServerPlayer player) {
                openDimensionSelector(player, event.getHand());
            }
            return;
        }
        if (!stack.is(SimplestoragemanagerModItems.STORAGE_MANAGER.get())) return;
        Level level = event.getLevel();
        Direction side = event.getFace();
        if (!event.getEntity().isShiftKeyDown()) {
            // Let the block receive the right-click first. The terminal is opened from
            // StorageManagerItem#useOn, which the interaction pipeline calls only when
            // the block did not consume the interaction. Never cancel this event here.
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide || !(event.getEntity() instanceof ServerPlayer player)) return;
        boolean enderChest = InventoryAdapter.isEnderChest(level, event.getPos());
        if (!enderChest && InventoryAdapter.itemHandlerAt(level, event.getPos(), side) == null) {
            player.sendSystemMessage(Component.translatable("message.simplestoragemanager.no_inventory"));
            return;
        }

        UUID id = ensureTerminalId(player, event.getHand());
        TerminalSavedData data = TerminalSavedData.get(player.serverLevel());
        UUID owner = data.owner(id);
        if (!TerminalOwnershipRules.canConnectInventory(owner, player.getUUID())) {
            player.sendSystemMessage(Component.translatable("message.simplestoragemanager.terminal_not_owner_connection"));
            return;
        }
        List<TerminalConnection> connections = new ArrayList<>(data.connections(id));
        int existing = -1;
        for (int i = 0; i < connections.size(); i++) {
            if (connections.get(i).containsBlock(level.dimension(), event.getPos())) {
                existing = i;
                break;
            }
        }
        if (existing >= 0) {
            TerminalConnection removed = connections.get(existing);
            connections.remove(existing);
            if (removed != null) {
                TerminalSavedData.get(player.serverLevel()).clearCustomName(removed.connectionId());
            }
            data.putConnections(id, connections);
            player.sendSystemMessage(Component.translatable("message.simplestoragemanager.disconnected",
                    event.getPos().getX(), event.getPos().getY(), event.getPos().getZ()));
            refreshOpenMenu(player);
            return;
        }

        if (enderChest) {
            for (TerminalConnection saved : connections) {
                if (InventoryAdapter.isEnderChestConnection(saved)) {
                    player.sendSystemMessage(Component.translatable(
                            "message.simplestoragemanager.ender_chest_already_connected"));
                    return;
                }
            }
        }

        MultiblockDiscovery.Result discovery = MultiblockDiscovery.discover(player.serverLevel(), event.getPos(), side);
        if (discovery.connection() == null) {
            player.sendSystemMessage(Component.translatable("message.simplestoragemanager.no_inventory"));
            return;
        }
        if (discovery.exceedsBounds()) {
            player.sendSystemMessage(Component.translatable("message.simplestoragemanager.multiblock_too_large"));
            return;
        }
        if (SimplestoragemanagerConfig.PROTECT_CONNECTED_INVENTORIES.get()
                && data.isConnectedToOtherTerminal(player.serverLevel(), id, discovery.connection())) {
            player.sendSystemMessage(Component.translatable("message.simplestoragemanager.inventory_already_connected"));
            return;
        }
        if (!data.claimOwner(id, player.getUUID())) {
            player.sendSystemMessage(Component.translatable("message.simplestoragemanager.terminal_not_owner_connection"));
            return;
        }
        TerminalConnection newConnection = discovery.connection();
        InventoryAdapter.Resolution initialResolution = InventoryAdapter.resolve(
                player.serverLevel(), newConnection, player, AccessRule.ALWAYS);
        if (initialResolution.adapter() != null) {
            newConnection = newConnection.withImplementationKind(
                    initialResolution.adapter().implementationKind());
        }
        connections.add(newConnection);
        TerminalSavedData.get(player.serverLevel()).clearCustomName(newConnection.connectionId());
        data.putConnections(id, connections);
        player.sendSystemMessage(Component.translatable("message.simplestoragemanager.connected",
                event.getPos().getX(), event.getPos().getY(), event.getPos().getZ()));
        refreshOpenMenu(player);
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getItemStack().is(SimplestoragemanagerModItems.DIMENSIONAL_INFINITY_UPGRADE.get())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (!event.getLevel().isClientSide && event.getEntity() instanceof ServerPlayer player) {
                openDimensionSelector(player, event.getHand());
            }
            return;
        }
        if (!event.getItemStack().is(SimplestoragemanagerModItems.STORAGE_MANAGER.get())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!event.getLevel().isClientSide && event.getEntity() instanceof ServerPlayer player) openTerminal(player, event.getHand());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!event.isCanceled() && event.getLevel() instanceof ServerLevel level) {
            TerminalSavedData.get(level).markBroken(level.dimension(), event.getPos());
        }
    }

    public static void openPinnedTerminal(ServerPlayer player, PinnedTerminalEntity terminal) {
        long tick = player.level().getGameTime();
        Long last = LAST_OPEN_TICK.get(player);
        if (last != null && last == tick) return;
        LAST_OPEN_TICK.put(player, tick);
        if (terminal.isRemoved() || !terminal.getPinnedStack().is(SimplestoragemanagerModItems.STORAGE_MANAGER.get())) return;
        MenuProvider provider = new MenuProvider() {
            @Override public Component getDisplayName() {
                return Component.translatable("gui.simplestoragemanager.storage_manager_gui.label_terminal");
            }
            @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player ignored) {
                return new StorageManagerGUIMenu(id, inventory, InteractionHand.MAIN_HAND, terminal);
            }
        };
        SimplestoragemanagerModMenus.openPinnedTerminal(player, terminal, provider);
    }

    public static void openTerminal(ServerPlayer player, InteractionHand hand) {
        long tick = player.level().getGameTime();
        Long last = LAST_OPEN_TICK.get(player);
        if (last != null && last == tick) return;
        LAST_OPEN_TICK.put(player, tick);
        ensureTerminalId(player, hand);
        MenuProvider provider = new MenuProvider() {
            @Override public Component getDisplayName() {
                return Component.translatable("gui.simplestoragemanager.storage_manager_gui.label_terminal");
            }

            @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player ignored) {
                return new StorageManagerGUIMenu(id, inventory, hand);
            }
        };
        SimplestoragemanagerModMenus.openTerminal(player, hand, provider);
    }

    private static void openDimensionSelector(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(SimplestoragemanagerModItems.DIMENSIONAL_INFINITY_UPGRADE.get())) return;
        List<String> dimensions = player.serverLevel().registryAccess()
                .registryOrThrow(Registries.DIMENSION).keySet()
                .stream().map(Object::toString).sorted().toList();
        Set<String> known = Set.copyOf(dimensions);
        List<String> selected = TerminalDataComponents.getDimensionSelection(stack)
                .stream().filter(known::contains).distinct().limit(5).toList();
        ModMessages.sendToPlayer(player,
                new DimensionalUpgradeOpenPayload(dimensions, selected, hand == InteractionHand.OFF_HAND));
    }

    public static UUID ensureTerminalId(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        UUID id = TerminalDataComponents.getTerminalId(stack);
        if (id == null) {
            id = UUID.randomUUID();
            TerminalDataComponents.setTerminalId(stack, id);
            player.getInventory().setChanged();
        }
        return id;
    }

    public static void refreshOpenMenu(ServerPlayer player) {
        if (player.containerMenu instanceof StorageManagerGUIMenu menu) {
            menu.refreshServerView();
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }
    }
}
