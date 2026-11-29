package net.interplay.simplestoragemanager.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.List;
import java.util.function.Supplier;

/** S→C: connection status change for one remote section. */
public record TerminalConnectionStatusPayload(int section, int status, Component label,
                                             List<TerminalViewPayload.VisibleSlot> visibleSlots,
                                             boolean refreshView) {
    public TerminalConnectionStatusPayload {
        visibleSlots = List.copyOf(visibleSlots);
    }

    public static void encode(TerminalConnectionStatusPayload message, FriendlyByteBuf buffer) {
        buffer.writeVarInt(message.section());
        buffer.writeVarInt(message.status());
        buffer.writeComponent(message.label() == null ? Component.empty() : message.label());
        TerminalViewPayload.writeVisibleSlots(buffer, message.visibleSlots());
        buffer.writeBoolean(message.refreshView());
    }

    public static TerminalConnectionStatusPayload decode(FriendlyByteBuf buffer) {
        int section = buffer.readVarInt();
        int status = buffer.readVarInt();
        Component label = buffer.readComponent();
        List<TerminalViewPayload.VisibleSlot> visibleSlots = TerminalViewPayload.readVisibleSlots(buffer);
        boolean refreshView = buffer.readBoolean();
        return new TerminalConnectionStatusPayload(section, status, label, visibleSlots, refreshView);
    }

    public static void handle(TerminalConnectionStatusPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        if (!context.getDirection().getReceptionSide().isClient()) {
            return;
        }
        context.enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> ClientPacketHandlers.applyConnectionStatus(message)));
    }

    public static void register() {
        ModMessages.register(TerminalConnectionStatusPayload.class,
                TerminalConnectionStatusPayload::encode, TerminalConnectionStatusPayload::decode,
                TerminalConnectionStatusPayload::handle, NetworkDirection.PLAY_TO_CLIENT);
    }
}
