package net.interplay.simplestoragemanager.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.interplay.simplestoragemanager.network.ModMessages;
import net.interplay.simplestoragemanager.network.PinnedTerminalActionMessage;

@Mod.EventBusSubscriber(modid = SimplestoragemanagerMod.MODID, value = Dist.CLIENT)
public final class PinnedTerminalKeyBindingTick {
    private PinnedTerminalKeyBindingTick() {}
    @SubscribeEvent public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !PinnedTerminalKeyMapping.PIN_TERMINAL.consumeClick()) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null || !Screen.hasShiftDown()) return;
        InteractionHand hand = minecraft.player.getItemInHand(InteractionHand.MAIN_HAND)
                .is(SimplestoragemanagerModItems.STORAGE_MANAGER.get())
                ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        ModMessages.sendToServer(new PinnedTerminalActionMessage(hand == InteractionHand.OFF_HAND));
    }
}
