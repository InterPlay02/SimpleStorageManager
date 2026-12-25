package net.interplay.simplestoragemanager.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** 1.21.11 removed the static Screen.hasShiftDown() helper; read the shift keys from GLFW. */
public final class ClientShiftKey {
    private ClientShiftKey() { }

    public static boolean isDown() {
        Window window = Minecraft.getInstance().getWindow();
        return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
    }
}
