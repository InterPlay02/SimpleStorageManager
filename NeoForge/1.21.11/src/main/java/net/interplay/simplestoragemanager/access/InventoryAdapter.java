package net.interplay.simplestoragemanager.access;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Nameable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.fml.ModList;
import net.interplay.simplestoragemanager.data.TerminalConnection;
import net.interplay.simplestoragemanager.integration.StorageDrawersManualClicks;
import net.interplay.simplestoragemanager.integration.SophisticatedStorageManualClicks;
import net.interplay.simplestoragemanager.world.TerminalSavedData;
import net.interplay.simplestoragemanager.data.TerminalConnection.ImplementationKind;

/** A live server-side view over one inventory structure. */
public final class InventoryAdapter {
    private final TerminalConnection connection;
    private final IItemHandler handler;
    private final Component displayName;
    private final ImplementationKind implementationKind;

    private InventoryAdapter(TerminalConnection connection, IItemHandler handler, Component displayName,
                             ImplementationKind implementationKind) {
        this.connection = connection;
        this.handler = handler;
        this.displayName = displayName;
        this.implementationKind = implementationKind;
    }
    public static boolean isEnderChestConnection(TerminalConnection connection) {
        return connection.implementationKind() == ImplementationKind.ENDER_CHEST;
    }

    public static boolean isEnderChest(Level level, BlockPos pos) {
        return level != null && level.isLoaded(pos)
                && level.getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.EnderChestBlock;
    }

    /** Storage presence check that also understands player-owned Ender Chest connections. */
    public static boolean hasStorage(Level level, BlockPos pos, Direction side, TerminalConnection connection) {
        if (isEnderChestConnection(connection)) return isEnderChest(level, pos);
        return level != null && level.getCapability(Capabilities.Item.BLOCK, pos, side) != null;
    }

    public static Resolution resolve(ServerLevel level, TerminalConnection connection, Player player, AccessRule accessRule) {
        if (level == null || !level.dimension().equals(connection.dimension())) {
            return new Resolution(ConnectionStatus.DIMENSION_MISSING, null);
        }
        if (!accessRule.allows(player, connection)) {
            return new Resolution(ConnectionStatus.BLOCK_REMOVED, null);
        }
        if (connection.broken()) {
            return new Resolution(ConnectionStatus.BLOCK_REMOVED, null);
        }

        if (isEnderChestConnection(connection)) {
            if (!isChunkLoaded(level, connection.pos())) {
                return new Resolution(ConnectionStatus.CHUNK_UNLOADED, null);
            }
            if (!isEnderChest(level, connection.pos())
                    || !TerminalSavedData.matchesCurrentBlock(level, connection, connection.pos())
                    || player == null) {
                return new Resolution(ConnectionStatus.BLOCK_REMOVED, null);
            }
            IItemHandler handler = IItemHandler.of(
                    VanillaContainerWrapper.of(player.getEnderChestInventory()));
            return new Resolution(ConnectionStatus.AVAILABLE, new InventoryAdapter(
                    connection, handler, Component.translatable("container.enderchest"),
                    ImplementationKind.ENDER_CHEST));
        }

        for (BlockPos member : connection.members()) {
            if (!isChunkLoaded(level, member)) {
                return new Resolution(ConnectionStatus.CHUNK_UNLOADED, null);
            }
            if (!TerminalSavedData.matchesCurrentBlock(level, connection, member)) {
                return new Resolution(ConnectionStatus.BLOCK_REMOVED, null);
            }
        }

        ResourceHandler<ItemResource> anchorHandler = null;
        for (BlockPos member : connection.members()) {
            ResourceHandler<ItemResource> memberHandler =
                    level.getCapability(Capabilities.Item.BLOCK, member, connection.side());
            if (memberHandler == null) {
                return new Resolution(ConnectionStatus.BLOCK_REMOVED, null);
            }
            if (anchorHandler == null) {
                anchorHandler = memberHandler;
            }
        }

        IItemHandler exposed = IItemHandler.of(anchorHandler);
        if (ModList.get().isLoaded("storagedrawers")) {
            exposed = StorageDrawersManualClicks.stabilize(
                    level, connection.pos(), connection.side(), exposed);
        }
        BlockEntity anchorEntity = level.getBlockEntity(connection.pos());
        BlockState state = level.getBlockState(connection.pos());
        ItemStack blockStack = new ItemStack(state.getBlock());
        Component name = anchorEntity instanceof Nameable nameable
                ? nameable.getDisplayName()
                : (blockStack.isEmpty() ? state.getBlock().getName() : blockStack.getHoverName());
        return new Resolution(ConnectionStatus.AVAILABLE, new InventoryAdapter(
                connection, exposed, name, implementationKind(
                        level, connection, exposed)));
    }

    private static ImplementationKind implementationKind(ServerLevel level, TerminalConnection connection,
                                                           IItemHandler handler) {
        if (ModList.get().isLoaded("storagedrawers")
                && StorageDrawersManualClicks.isStableHandler(handler)) {
            return ImplementationKind.STORAGE_DRAWERS;
        }
        InventoryAdapter probe = new InventoryAdapter(connection, handler, Component.empty(),
                ImplementationKind.UNKNOWN);
        if (ModList.get().isLoaded("sophisticatedbackpacks")
                || ModList.get().isLoaded("sophisticatedstorage")) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                if (SophisticatedStorageManualClicks.supports(level, probe, slot)) {
                    return ImplementationKind.SOPHISTICATED;
                }
            }
        }
        if (handler instanceof InvWrapper || handler instanceof SidedInvWrapper) {
            return ImplementationKind.VANILLA_CONTAINER;
        }
        return ImplementationKind.MODDED_HANDLER;
    }

    public TerminalConnection connection() { return connection; }
    public IItemHandler handler() { return handler; }
    public Component displayName() { return displayName; }
    public ImplementationKind implementationKind() { return implementationKind; }
    public int getSlots() { return handler.getSlots(); }

    public static boolean isChunkLoaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    public record Resolution(ConnectionStatus status, InventoryAdapter adapter) { }

}
