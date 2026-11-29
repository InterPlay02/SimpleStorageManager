package net.interplay.simplestoragemanager.item;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

import javax.annotation.Nullable;

public class MultidimensionalInfinityUpgradeItem extends Item {
    public MultidimensionalInfinityUpgradeItem() {
        super(new Item.Properties());
    }

    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged && !oldStack.equals(newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltipComponents,
                                TooltipFlag tooltipFlag) {
        if (Screen.hasShiftDown()) {
            UpgradeTooltip.appendDescription(tooltipComponents,
                    "item.simplestoragemanager.multidimensional_infinity_upgrade.description");
        } else {
            tooltipComponents.add(Component.translatable("item.simplestoragemanager.upgrade.tooltip",
                    Minecraft.getInstance().options.keyShift.getTranslatedKeyMessage())
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
