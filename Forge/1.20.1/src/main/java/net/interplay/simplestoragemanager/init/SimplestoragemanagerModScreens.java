package net.interplay.simplestoragemanager.init;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;

/** Client-only menu screen registration. Never loaded on a dedicated server. */
@Mod.EventBusSubscriber(modid = SimplestoragemanagerMod.MODID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SimplestoragemanagerModScreens {
    private SimplestoragemanagerModScreens() {
    }

    @SubscribeEvent
    public static void clientLoad(FMLClientSetupEvent event) {
        event.enqueueWork(() -> net.minecraft.client.gui.screens.MenuScreens.register(
                SimplestoragemanagerModMenus.STORAGE_MANAGER_GUI.get(), StorageManagerGUIScreen::new));
    }

    public interface ScreenAccessor {
        void updateMenuState(int elementType, String name, Object elementState);
    }
}
