package net.interplay.simplestoragemanager.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModEntities;

@Mod.EventBusSubscriber(modid = SimplestoragemanagerMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PinnedTerminalClientEvents {
    private PinnedTerminalClientEvents() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SimplestoragemanagerModEntities.PINNED_TERMINAL.get(), PinnedTerminalRenderer::new);
    }
}
