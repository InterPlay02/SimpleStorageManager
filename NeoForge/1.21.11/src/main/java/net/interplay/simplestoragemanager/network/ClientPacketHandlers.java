package net.interplay.simplestoragemanager.network;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.client.gui.DimensionalUpgradeSelectionScreen;
import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModMenus;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModScreens;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

/**
 * Client-only side effects of server-to-client packets. Kept out of the common
 * payload records so that a dedicated server never loads {@code net.minecraft.client}
 * classes or the mod's GUI classes.
 *
 * <p>NeoForge 21.11 registers client handlers separately from the common (server)
 * handlers, so this class also claims the client handlers for the client-bound
 * payload types registered by {@link SimplestoragemanagerMod#addNetworkMessage}.
 */
@EventBusSubscriber(modid = SimplestoragemanagerMod.MODID, value = Dist.CLIENT)
public final class ClientPacketHandlers {
    private ClientPacketHandlers() {
    }

    @SubscribeEvent
    public static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(DimensionalUpgradeOpenPayload.TYPE, ClientPacketHandlers::handleDimensionalUpgradeOpen);
        event.register(DimensionalUpgradeSaveResultPayload.TYPE, ClientPacketHandlers::handleDimensionalSaveResult);
        event.register(MenuStateUpdateMessage.TYPE, ClientPacketHandlers::handleMenuStateUpdate);
        event.register(TerminalConnectionStatusPayload.TYPE, ClientPacketHandlers::applyConnectionStatus);
        event.register(TerminalShiftDragPreviewPayload.TYPE, ClientPacketHandlers::applyShiftDragPreview);
        event.register(TerminalViewPayload.TYPE, ClientPacketHandlers::applyView);
    }

    public static void handleDimensionalUpgradeOpen(DimensionalUpgradeOpenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> Minecraft.getInstance().setScreen(
                new DimensionalUpgradeSelectionScreen(payload.dimensions(), payload.selected(), payload.offhand())));
    }

    public static void handleDimensionalSaveResult(DimensionalUpgradeSaveResultPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (Minecraft.getInstance().screen instanceof DimensionalUpgradeSelectionScreen screen) {
                screen.handleSaveResult(payload.success());
            }
        });
    }

    public static void handleMenuStateUpdate(MenuStateUpdateMessage message, IPayloadContext context) {
        if (!MenuStateUpdateMessage.isValid(message)) return;
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof SimplestoragemanagerModMenus.MenuAccessor menu) {
                menu.getMenuState().put(message.elementType() + ":" + message.name(), message.elementState());
                if (Minecraft.getInstance().screen instanceof SimplestoragemanagerModScreens.ScreenAccessor accessor) {
                    accessor.updateMenuState(message.elementType(), message.name(), message.elementState());
                }
            }
        }).exceptionally(e -> {
            context.connection().disconnect(Component.literal(e.getMessage()));
            return null;
        });
    }

    public static void applyConnectionStatus(TerminalConnectionStatusPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof StorageManagerGUIMenu menu) {
                menu.applyConnectionStatus(payload.section(), payload.status(), payload.label());
            }
            if (Minecraft.getInstance().screen instanceof StorageManagerGUIScreen screen) {
                screen.applyConnectionStatus(payload);
            }
        });
    }

    public static void applyShiftDragPreview(TerminalShiftDragPreviewPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (Minecraft.getInstance().screen instanceof StorageManagerGUIScreen screen) {
                screen.applyShiftDragPreview(payload);
            }
        });
    }

    public static void applyView(TerminalViewPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof StorageManagerGUIMenu menu) {
                menu.applyView(payload);
            }
            if (Minecraft.getInstance().screen instanceof StorageManagerGUIScreen screen) {
                screen.applyView(payload);
            }
        });
    }
}
