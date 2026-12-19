package net.interplay.simplestoragemanager.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;

@Mod.EventBusSubscriber(modid = SimplestoragemanagerMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PinnedTerminalKeyMapping {
    public static final KeyMapping PIN_TERMINAL = new KeyMapping(
            "key.simplestoragemanager.pin_terminal", KeyConflictContext.IN_GAME, KeyModifier.SHIFT,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_DELETE, "key.categories.simplestoragemanager");
    private PinnedTerminalKeyMapping() {}
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event) { event.register(PIN_TERMINAL); }
}
