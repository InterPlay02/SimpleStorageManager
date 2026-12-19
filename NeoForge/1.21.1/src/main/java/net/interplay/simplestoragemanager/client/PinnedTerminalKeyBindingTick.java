package net.interplay.simplestoragemanager.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.interplay.simplestoragemanager.network.PinnedTerminalActionPayload;

@EventBusSubscriber(modid = SimplestoragemanagerMod.MODID, value = Dist.CLIENT)
public final class PinnedTerminalKeyBindingTick {
    private PinnedTerminalKeyBindingTick() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        while (PinnedTerminalKeyBinding.PIN_TERMINAL.consumeClick()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null || minecraft.screen != null || !Screen.hasShiftDown()) continue;
            InteractionHand hand = minecraft.player.getItemInHand(InteractionHand.MAIN_HAND)
                    .is(SimplestoragemanagerModItems.STORAGE_MANAGER.get())
                    ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            PacketDistributor.sendToServer(new PinnedTerminalActionPayload(hand == InteractionHand.OFF_HAND));
        }
    }
}
