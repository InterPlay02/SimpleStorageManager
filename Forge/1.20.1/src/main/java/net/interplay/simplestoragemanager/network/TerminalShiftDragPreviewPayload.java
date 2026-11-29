package net.interplay.simplestoragemanager.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** S→C: final shift-drag preview, kept identical to the 1.21.1 snapshot layout. */
public record TerminalShiftDragPreviewPayload(long requestId, boolean complete,
                                             List<SourceResult> sources,
                                             List<RemoteResult> destinations,
                                             List<PlayerResult> playerDestinations) {
    public TerminalShiftDragPreviewPayload {
        sources = List.copyOf(sources);
        destinations = List.copyOf(destinations);
        playerDestinations = List.copyOf(playerDestinations);
    }

    public static void encode(TerminalShiftDragPreviewPayload message, FriendlyByteBuf buffer) {
        buffer.writeVarLong(message.requestId());
        buffer.writeBoolean(message.complete());
        buffer.writeVarInt(message.sources().size());
        for (SourceResult source : message.sources()) {
            buffer.writeVarInt(source.menuSlot());
            TerminalViewPayload.writeStack(buffer, source.remaining());
        }
        buffer.writeVarInt(message.destinations().size());
        for (RemoteResult destination : message.destinations()) {
            buffer.writeVarInt(destination.section());
            buffer.writeVarInt(destination.slot());
            buffer.writeUUID(destination.connectionId());
            buffer.writeVarInt(destination.storageSlot());
            TerminalViewPayload.writeStack(buffer, destination.stack());
        }
        buffer.writeVarInt(message.playerDestinations().size());
        for (PlayerResult result : message.playerDestinations()) {
            buffer.writeVarInt(result.menuSlot());
            TerminalViewPayload.writeStack(buffer, result.stack());
        }
    }

    public static TerminalShiftDragPreviewPayload decode(FriendlyByteBuf buffer) {
        long requestId = buffer.readVarLong();
        boolean complete = buffer.readBoolean();
        int sourceCount = buffer.readVarInt();
        List<SourceResult> sources = new ArrayList<>(Math.max(0, Math.min(sourceCount, 4096)));
        for (int i = 0; i < sourceCount; i++) {
            sources.add(new SourceResult(buffer.readVarInt(), TerminalViewPayload.readStack(buffer)));
        }
        int destinationCount = buffer.readVarInt();
        List<RemoteResult> destinations = new ArrayList<>(Math.max(0, Math.min(destinationCount, 4096)));
        for (int i = 0; i < destinationCount; i++) {
            int section = buffer.readVarInt();
            int slot = buffer.readVarInt();
            UUID connectionId = buffer.readUUID();
            int storageSlot = buffer.readVarInt();
            ItemStack stack = TerminalViewPayload.readStack(buffer);
            destinations.add(new RemoteResult(section, slot, connectionId, storageSlot, stack));
        }
        int playerCount = buffer.readVarInt();
        List<PlayerResult> playerDestinations = new ArrayList<>(Math.max(0, Math.min(playerCount, 4096)));
        for (int i = 0; i < playerCount; i++) {
            playerDestinations.add(new PlayerResult(buffer.readVarInt(), TerminalViewPayload.readStack(buffer)));
        }
        return new TerminalShiftDragPreviewPayload(requestId, complete, sources, destinations, playerDestinations);
    }

    public static void handle(TerminalShiftDragPreviewPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        if (!context.getDirection().getReceptionSide().isClient()) {
            return;
        }
        context.enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> ClientPacketHandlers.applyShiftDragPreview(message)));
    }

    public static void register() {
        ModMessages.register(TerminalShiftDragPreviewPayload.class,
                TerminalShiftDragPreviewPayload::encode, TerminalShiftDragPreviewPayload::decode,
                TerminalShiftDragPreviewPayload::handle, NetworkDirection.PLAY_TO_CLIENT);
    }

    public record SourceResult(int menuSlot, ItemStack remaining) {
        public SourceResult {
            remaining = remaining == null ? ItemStack.EMPTY : remaining.copy();
        }

        @Override
        public ItemStack remaining() {
            return remaining.copy();
        }
    }

    public record PlayerResult(int menuSlot, ItemStack stack) {
        public PlayerResult {
            stack = stack == null ? ItemStack.EMPTY : stack.copy();
        }

        @Override
        public ItemStack stack() {
            return stack.copy();
        }
    }

    public record RemoteResult(int section, int slot, UUID connectionId,
                               int storageSlot, ItemStack stack) {
        private static final UUID NO_CONNECTION = new UUID(0L, 0L);

        public RemoteResult(int section, int slot, ItemStack stack) {
            this(section, slot, NO_CONNECTION, slot, stack);
        }

        public RemoteResult {
            connectionId = connectionId == null ? NO_CONNECTION : connectionId;
            storageSlot = Math.max(0, storageSlot);
            stack = stack == null ? ItemStack.EMPTY : stack.copy();
        }

        @Override
        public ItemStack stack() {
            return stack.copy();
        }
    }
}
