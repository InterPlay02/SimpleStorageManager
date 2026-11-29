package net.interplay.simplestoragemanager.init;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import net.interplay.simplestoragemanager.SimplestoragemanagerMod;

@Mod.EventBusSubscriber(modid = SimplestoragemanagerMod.MODID,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SimplestoragemanagerModTabs {
    private SimplestoragemanagerModTabs() {
    }

    @SubscribeEvent
    public static void buildTabContentsVanilla(BuildCreativeModeTabContentsEvent tabData) {
        if (tabData.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            tabData.accept(SimplestoragemanagerModItems.STORAGE_MANAGER.get());
            tabData.accept(SimplestoragemanagerModItems.INFINITY_UPGRADE.get());
            tabData.accept(SimplestoragemanagerModItems.DIMENSIONAL_INFINITY_UPGRADE.get());
            tabData.accept(SimplestoragemanagerModItems.MULTIDIMENSIONAL_INFINITY_UPGRADE.get());
        }
    }
}
