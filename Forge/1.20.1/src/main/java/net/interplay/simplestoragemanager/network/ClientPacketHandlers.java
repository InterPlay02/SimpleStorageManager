package net.interplay.simplestoragemanager.network;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import net.interplay.simplestoragemanager.client.gui.DimensionalUpgradeSelectionScreen;
import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModMenus;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModScreens;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

/** Client-only side effects of S→C packets. Kept out of common packet classes so a
 * dedicated server never loads {@code net.minecraft.client} classes. */
@OnlyIn(Dist.CLIENT)
public final class ClientPacketHandlers {
    private ClientPacketHandlers() {
    }

    public static void handleMenuStateUpdate(MenuStateUpdateMessage message) {
        Player player = Minecraft.getInstance().player;
        if (player == null
                || !(player.containerMenu instanceof SimplestoragemanagerModMenus.MenuAccessor menu)) {
            return;
        }
        menu.getMenuState().put(message.elementType() + ":" + message.name(), message.elementState());
        if (Minecraft.getInstance().screen instanceof SimplestoragemanagerModScreens.ScreenAccessor accessor) {
            accessor.updateMenuState(message.elementType(), message.name(), message.elementState());
        }
    }

    public static void openDimensionalScreen(DimensionalUpgradeOpenPayload message) {
        Minecraft.getInstance().setScreen(new DimensionalUpgradeSelectionScreen(
                message.dimensions(), message.selected(), message.offhand()));
    }

    public static void handleDimensionalSaveResult(DimensionalUpgradeSaveResultPayload message) {
        if (Minecraft.getInstance().screen instanceof DimensionalUpgradeSelectionScreen screen) {
            screen.handleSaveResult(message.success());
        }
    }

    public static void applyView(TerminalViewPayload message) {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof StorageManagerGUIMenu menu) {
            menu.applyView(message);
        }
        if (Minecraft.getInstance().screen instanceof StorageManagerGUIScreen screen) {
            screen.applyView(message);
        }
    }

    public static void applyConnectionStatus(TerminalConnectionStatusPayload message) {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof StorageManagerGUIMenu menu) {
            menu.applyConnectionStatus(message.section(), message.status(), message.label());
        }
        if (Minecraft.getInstance().screen instanceof StorageManagerGUIScreen screen) {
            screen.applyConnectionStatus(message);
        }
    }

    public static void applyShiftDragPreview(TerminalShiftDragPreviewPayload message) {
        if (Minecraft.getInstance().screen instanceof StorageManagerGUIScreen screen) {
            screen.applyShiftDragPreview(message);
        }
    }
}
