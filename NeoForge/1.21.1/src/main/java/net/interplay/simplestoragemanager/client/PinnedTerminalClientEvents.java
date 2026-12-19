package net.interplay.simplestoragemanager.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModEntities;

@EventBusSubscriber(modid = SimplestoragemanagerMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PinnedTerminalClientEvents {
    private PinnedTerminalClientEvents() {}
    @SubscribeEvent public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SimplestoragemanagerModEntities.PINNED_TERMINAL.get(), PinnedTerminalRenderer::new);
    }
}
