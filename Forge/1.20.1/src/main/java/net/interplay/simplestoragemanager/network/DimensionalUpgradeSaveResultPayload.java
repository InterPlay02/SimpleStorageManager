package net.interplay.simplestoragemanager.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.client.gui.DimensionalUpgradeSelectionScreen;

import java.util.function.Supplier;

/** S→C: result of validating and saving the dimensional upgrade selection. */
public record DimensionalUpgradeSaveResultPayload(boolean success) {
    public static void encode(DimensionalUpgradeSaveResultPayload message, FriendlyByteBuf buffer) {
        buffer.writeBoolean(message.success());
    }

    public static DimensionalUpgradeSaveResultPayload decode(FriendlyByteBuf buffer) {
        return new DimensionalUpgradeSaveResultPayload(buffer.readBoolean());
    }

    public static void handle(DimensionalUpgradeSaveResultPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        if (!context.getDirection().getReceptionSide().isClient()) {
            return;
        }
        context.enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> ClientPacketHandlers.handleDimensionalSaveResult(message)));
    }

    public static void register() {
        ModMessages.register(DimensionalUpgradeSaveResultPayload.class,
                DimensionalUpgradeSaveResultPayload::encode, DimensionalUpgradeSaveResultPayload::decode,
                DimensionalUpgradeSaveResultPayload::handle, NetworkDirection.PLAY_TO_CLIENT);
    }
}
