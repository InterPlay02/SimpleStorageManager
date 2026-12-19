package net.interplay.simplestoragemanager;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import net.interplay.simplestoragemanager.config.SimplestoragemanagerConfig;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModEntities;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModMenus;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModRecipes;
import net.interplay.simplestoragemanager.network.ModMessages;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Mod bootstrap, config registration and server-tick connection checks. */
@Mod(SimplestoragemanagerMod.MODID)
public class SimplestoragemanagerMod {
    public static final Logger LOGGER = LogManager.getLogger(SimplestoragemanagerMod.class);
    public static final String MODID = "simplestoragemanager";

    public SimplestoragemanagerMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, SimplestoragemanagerConfig.SERVER_SPEC);

        MinecraftForge.EVENT_BUS.register(this);
        modEventBus.addListener(this::commonSetup);

        SimplestoragemanagerModItems.REGISTRY.register(modEventBus);
        SimplestoragemanagerModEntities.REGISTRY.register(modEventBus);
        SimplestoragemanagerModRecipes.REGISTRY.register(modEventBus);
        SimplestoragemanagerModMenus.REGISTRY.register(modEventBus);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        ModMessages.registerAll();
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof StorageManagerGUIMenu menu) {
                menu.tickConnectionAvailability();
            }
        }
    }
}
