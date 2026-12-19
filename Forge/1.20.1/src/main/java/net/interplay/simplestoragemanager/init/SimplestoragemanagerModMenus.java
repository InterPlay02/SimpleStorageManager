package net.interplay.simplestoragemanager.init;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.network.MenuStateUpdateMessage;
import net.interplay.simplestoragemanager.network.ModMessages;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.HashMap;
import java.util.Map;

public final class SimplestoragemanagerModMenus {
    public static final DeferredRegister<MenuType<?>> REGISTRY =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, SimplestoragemanagerMod.MODID);

    public static final RegistryObject<MenuType<StorageManagerGUIMenu>> STORAGE_MANAGER_GUI =
            REGISTRY.register("storage_manager_gui",
                    () -> IForgeMenuType.create(StorageManagerGUIMenu::new));

    /** Opens the terminal with the interaction hand written as one byte of extra data. */
    public static void openTerminal(ServerPlayer player, net.minecraft.world.InteractionHand hand,
                                    MenuProvider provider) {
        NetworkHooks.openScreen(player, provider,
                buffer -> buffer.writeByte(hand == net.minecraft.world.InteractionHand.MAIN_HAND ? 0 : 1));
    }

    public static void openPinnedTerminal(ServerPlayer player, net.interplay.simplestoragemanager.entity.PinnedTerminalEntity terminal,
                                          MenuProvider provider) {
        NetworkHooks.openScreen(player, provider, buffer -> buffer.writeByte(0).writeBoolean(true).writeInt(terminal.getId()));
    }

    public interface MenuAccessor {
        Map<String, Object> getMenuState();

        Map<Integer, Slot> getSlots();

        default void sendMenuStateUpdate(Player player, int elementType, String name, Object elementState,
                                         boolean needClientUpdate) {
            getMenuState().put(elementType + ":" + name, elementState);
            if (player instanceof ServerPlayer serverPlayer) {
                ModMessages.sendToPlayer(serverPlayer,
                        new MenuStateUpdateMessage(elementType, name, elementState));
            } else if (player.level().isClientSide) {
                if (Minecraft.getInstance().screen instanceof SimplestoragemanagerModScreens.ScreenAccessor accessor
                        && needClientUpdate) {
                    accessor.updateMenuState(elementType, name, elementState);
                }
                ModMessages.sendToServer(new MenuStateUpdateMessage(elementType, name, elementState));
            }
        }

        default <T> T getMenuState(int elementType, String name, Class<T> valueType, T defaultValue) {
            Object value = getMenuState().getOrDefault(elementType + ":" + name, defaultValue);
            return value == null || !valueType.isInstance(value) ? defaultValue : valueType.cast(value);
        }
    }

    private SimplestoragemanagerModMenus() {
    }
}
