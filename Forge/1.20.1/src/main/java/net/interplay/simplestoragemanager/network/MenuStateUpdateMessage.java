package net.interplay.simplestoragemanager.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.init.SimplestoragemanagerModMenus;

import java.util.function.Supplier;

/**
 * Synchronises a single menu state entry. The original packet is bidirectional: the server
 * sends state to the owning player and the client sends local edits back to the server, so it
 * is registered with the direction-less {@code ModMessages.register(...)} overload.
 */
public record MenuStateUpdateMessage(int elementType, String name, Object elementState) {
    public static void encode(MenuStateUpdateMessage message, FriendlyByteBuf buffer) {
        buffer.writeInt(message.elementType());
        buffer.writeUtf(message.name());
        if (message.elementType() == 0) {
            buffer.writeUtf((String) message.elementState());
        } else if (message.elementType() == 1) {
            buffer.writeBoolean((boolean) message.elementState());
        } else if (message.elementType() == 2 && message.elementState() instanceof Number number) {
            buffer.writeDouble(number.doubleValue());
        }
    }

    public static MenuStateUpdateMessage decode(FriendlyByteBuf buffer) {
        int elementType = buffer.readInt();
        String name = buffer.readUtf();
        Object elementState = null;
        if (elementType == 0) {
            elementState = buffer.readUtf();
        } else if (elementType == 1) {
            elementState = buffer.readBoolean();
        } else if (elementType == 2) {
            elementState = buffer.readDouble();
        }
        return new MenuStateUpdateMessage(elementType, name, elementState);
    }

    public static void handle(MenuStateUpdateMessage message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);

        // Original authority/size validation, kept verbatim.
        if (message.name().length() > 256
                || message.elementState() instanceof String text && text.length() > 8192) {
            return;
        }

        boolean clientSide = context.getDirection().getReceptionSide().isClient();
        context.enqueueWork(() -> {
            if (clientSide) {
                net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                        net.minecraftforge.api.distmarker.Dist.CLIENT,
                        () -> () -> ClientPacketHandlers.handleMenuStateUpdate(message));
                return;
            }
            net.minecraft.server.level.ServerPlayer player = context.getSender();
            if (player == null
                    || !(player.containerMenu instanceof SimplestoragemanagerModMenus.MenuAccessor menu)) {
                return;
            }
            menu.getMenuState().put(message.elementType() + ":" + message.name(), message.elementState());
        }).exceptionally(error -> {
            String reason = error.getMessage() == null ? "Menu state update failed" : error.getMessage();
            context.getNetworkManager().disconnect(Component.literal(reason));
            return null;
        });
    }

    public static void register() {
        ModMessages.register(MenuStateUpdateMessage.class,
                MenuStateUpdateMessage::encode, MenuStateUpdateMessage::decode, MenuStateUpdateMessage::handle);
    }
}
