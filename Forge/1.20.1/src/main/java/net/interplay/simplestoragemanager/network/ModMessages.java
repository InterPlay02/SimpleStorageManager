package net.interplay.simplestoragemanager.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import net.interplay.simplestoragemanager.SimplestoragemanagerMod;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Central SimpleChannel and registration helpers for every mod packet. */
public final class ModMessages {
    public static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SimplestoragemanagerMod.MODID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private static int nextId = 0;

    private ModMessages() {
    }

    public static <T> void register(Class<T> type,
                                    BiConsumer<T, FriendlyByteBuf> encoder,
                                    Function<FriendlyByteBuf, T> decoder,
                                    BiConsumer<T, Supplier<NetworkEvent.Context>> handler,
                                    NetworkDirection direction) {
        CHANNEL.registerMessage(nextId++, type, encoder, decoder, handler,
                java.util.Optional.of(direction));
    }

    /** Bidirectional registration (no direction restriction on receipt). */
    public static <T> void register(Class<T> type,
                                    BiConsumer<T, FriendlyByteBuf> encoder,
                                    Function<FriendlyByteBuf, T> decoder,
                                    BiConsumer<T, Supplier<NetworkEvent.Context>> handler) {
        CHANNEL.registerMessage(nextId++, type, encoder, decoder, handler);
    }

    /** Calls every payload's static register() in a deterministic order. */
    public static void registerAll() {
        MenuStateUpdateMessage.register();
        DimensionalUpgradeOpenPayload.register();
        DimensionalUpgradeSavePayload.register();
        DimensionalUpgradeSaveResultPayload.register();
        TerminalViewPayload.register();
        TerminalViewRequestPayload.register();
        TerminalConnectionStatusPayload.register();
        TerminalFilterSavePayload.register();
        TerminalStorageClickPayload.register();
        TerminalShiftDragPreviewRequestPayload.register();
        TerminalShiftDragPreviewPayload.register();
        TerminalRenamePayload.register();
        TerminalOrganizePayload.register();
        TerminalLockTogglePayload.register();
        TerminalClearCraftingPayload.register();
        TerminalNoticeDismissPayload.register();
        PinnedTerminalActionMessage.register();
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    public static void sendToPlayer(net.minecraft.server.level.ServerPlayer player, Object message) {
        CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player), message);
    }
}
