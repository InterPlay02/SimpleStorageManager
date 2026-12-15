package net.interplay.simplestoragemanager.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraftforge.common.capabilities.ICapabilityProvider;

import net.interplay.simplestoragemanager.data.TerminalDataComponents;
import net.interplay.simplestoragemanager.event.TerminalInteractionEvents;
import net.interplay.simplestoragemanager.item.inventory.StorageManagerInventoryCapability;

import javax.annotation.Nullable;

public class StorageManagerItem extends Item {
    public StorageManagerItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(TerminalDataComponents.isAdvanced(stack)
                ? "item.simplestoragemanager.storage_manager_advanced"
                : "item.simplestoragemanager.storage_manager");
    }

    /**
     * Called by the interaction pipeline only if the clicked block did not consume the
     * right-click, so the target always gets its normal interaction first.
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() instanceof ServerPlayer player && !player.isShiftKeyDown()
                && !context.getLevel().isClientSide) {
            TerminalInteractionEvents.openTerminal(player, context.getHand());
        }
        return InteractionResult.PASS;
    }

    /** Same rule for living entities: open only when the entity did not consume the click. */
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            TerminalInteractionEvents.openTerminal(serverPlayer, hand);
        }
        return InteractionResult.PASS;
    }

    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged && !oldStack.equals(newStack);
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new StorageManagerInventoryCapability(stack);
    }
}
