package net.interplay.simplestoragemanager.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.client.gui.DimensionalUpgradeSelectionScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** S→C: asks the client to open the dimensional upgrade selection screen. */
public record DimensionalUpgradeOpenPayload(List<String> dimensions, List<String> selected, boolean offhand) {
    public DimensionalUpgradeOpenPayload {
        dimensions = List.copyOf(dimensions);
        selected = List.copyOf(selected);
    }

    public static void encode(DimensionalUpgradeOpenPayload message, FriendlyByteBuf buffer) {
        writeStrings(buffer, message.dimensions());
        writeStrings(buffer, message.selected());
        buffer.writeBoolean(message.offhand());
    }

    public static DimensionalUpgradeOpenPayload decode(FriendlyByteBuf buffer) {
        List<String> dimensions = readStrings(buffer);
        List<String> selected = readStrings(buffer);
        boolean offhand = buffer.readBoolean();
        return new DimensionalUpgradeOpenPayload(dimensions, selected, offhand);
    }

    private static void writeStrings(FriendlyByteBuf buffer, List<String> values) {
        buffer.writeVarInt(values.size());
        for (String value : values) {
            buffer.writeUtf(value);
        }
    }

    private static List<String> readStrings(FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        List<String> values = new ArrayList<>(Math.max(0, Math.min(size, 1024)));
        for (int i = 0; i < size; i++) {
            values.add(buffer.readUtf());
        }
        return values;
    }

    public static void handle(DimensionalUpgradeOpenPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        if (!context.getDirection().getReceptionSide().isClient()) {
            return;
        }
        context.enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> ClientPacketHandlers.openDimensionalScreen(message)));
    }

    public static void register() {
        ModMessages.register(DimensionalUpgradeOpenPayload.class,
                DimensionalUpgradeOpenPayload::encode, DimensionalUpgradeOpenPayload::decode,
                DimensionalUpgradeOpenPayload::handle, NetworkDirection.PLAY_TO_CLIENT);
    }
}
