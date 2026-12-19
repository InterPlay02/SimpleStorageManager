package net.interplay.simplestoragemanager.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = SimplestoragemanagerMod.MODID, value = Dist.CLIENT)
public final class PinnedTerminalKeyBinding {
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(
            Identifier.fromNamespaceAndPath(SimplestoragemanagerMod.MODID, "controls"));
    public static final KeyMapping PIN_TERMINAL = new KeyMapping(
            "key.simplestoragemanager.pin_terminal", KeyConflictContext.IN_GAME, KeyModifier.SHIFT,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_DELETE, CATEGORY);

    private PinnedTerminalKeyBinding() {}

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(PIN_TERMINAL);
    }
}
