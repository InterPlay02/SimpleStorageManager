package net.interplay.simplestoragemanager.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.interplay.simplestoragemanager.network.PinnedTerminalActionPayload;
import org.lwjgl.glfw.GLFW;

/** Shift+Delete pins the held manager onto the targeted face or unpins the targeted manager. */
public final class PinnedTerminalKeyBinding {
    private static final KeyMapping PIN_TERMINAL = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.simplestoragemanager.pin_terminal", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_DELETE,
            "key.categories.simplestoragemanager"));

    private PinnedTerminalKeyBinding() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (PIN_TERMINAL.consumeClick()) {
                if (client.player == null || client.screen != null || !Screen.hasShiftDown()) continue;
                InteractionHand hand = client.player.getItemInHand(InteractionHand.MAIN_HAND)
                        .is(SimplestoragemanagerModItems.STORAGE_MANAGER)
                        ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                ClientPlayNetworking.send(new PinnedTerminalActionPayload((byte) (hand == InteractionHand.MAIN_HAND ? 0 : 1)));
            }
        });
    }
}
