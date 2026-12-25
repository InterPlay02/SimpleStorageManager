package net.interplay.simplestoragemanager.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.interplay.simplestoragemanager.ClientBridge;
import net.interplay.simplestoragemanager.network.ClientPayloadHandlers;
import net.interplay.simplestoragemanager.config.SimplestoragemanagerConfig;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModScreens;
import net.interplay.simplestoragemanager.item.UpgradeTooltip;
import net.interplay.simplestoragemanager.network.ServerConfigSyncPayload;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModEntities;
import net.interplay.simplestoragemanager.integration.RecipeViewerPriority;

/** Client entrypoint: screens, S2C receivers and client-only hooks. */
public final class SimpleStorageManagerClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        SimplestoragemanagerModScreens.register();
        EntityRendererRegistry.register(SimplestoragemanagerModEntities.PINNED_TERMINAL, PinnedTerminalRenderer::new);
        PinnedTerminalKeyBinding.register();
        ClientPayloadHandlers.register();
        ClientBridgeSetup.register();
        UpgradeTooltip.register();
        RecipeViewerPriority.register(); // EMI > REI > JEI enquanto o terminal está aberto

        ClientBridge.menuStateSender = ClientPlayNetworking::send;
        ClientBridge.configHandler = payload ->
                SimplestoragemanagerConfig.setSyncedScrollSpeed(payload.scrollSpeed());
        ClientPlayNetworking.registerGlobalReceiver(ServerConfigSyncPayload.TYPE, (payload, context) ->
                ClientBridge.configHandler.accept(payload));
    }
}
