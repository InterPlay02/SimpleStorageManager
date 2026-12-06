package net.interplay.simplestoragemanager.item;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.TooltipContext;

import java.util.function.Consumer;

public class MultidimensionalInfinityUpgradeItem extends Item {
    public MultidimensionalInfinityUpgradeItem(Item.Properties props) { super(props); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay tooltipDisplay, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        boolean showDescription = Minecraft.getInstance().hasShiftDown();
        if (showDescription) {
            UpgradeTooltip.appendDescription(tooltipAdder, "item.simplestoragemanager.multidimensional_infinity_upgrade.description");
        } else {
            tooltipAdder.accept(Component.translatable("item.simplestoragemanager.upgrade.tooltip", Minecraft.getInstance().options.keyShift.getTranslatedKeyMessage()).withStyle(ChatFormatting.GRAY));
        }
    }
}
