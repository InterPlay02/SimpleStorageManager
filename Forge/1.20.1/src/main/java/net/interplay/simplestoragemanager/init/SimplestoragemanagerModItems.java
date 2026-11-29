package net.interplay.simplestoragemanager.init;

import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.item.DimensionalInfinityUpgradeItem;
import net.interplay.simplestoragemanager.item.InfinityUpgradeItem;
import net.interplay.simplestoragemanager.item.MultidimensionalInfinityUpgradeItem;
import net.interplay.simplestoragemanager.item.StorageManagerItem;

public final class SimplestoragemanagerModItems {
    public static final DeferredRegister<Item> REGISTRY =
            DeferredRegister.create(ForgeRegistries.ITEMS, SimplestoragemanagerMod.MODID);

    public static final RegistryObject<Item> STORAGE_MANAGER =
            REGISTRY.register("storage_manager", StorageManagerItem::new);
    public static final RegistryObject<Item> INFINITY_UPGRADE =
            REGISTRY.register("infinity_upgrade", InfinityUpgradeItem::new);
    public static final RegistryObject<Item> DIMENSIONAL_INFINITY_UPGRADE =
            REGISTRY.register("dimensional_infinity_upgrade", DimensionalInfinityUpgradeItem::new);
    public static final RegistryObject<Item> MULTIDIMENSIONAL_INFINITY_UPGRADE =
            REGISTRY.register("multidimensional_infinity_upgrade", MultidimensionalInfinityUpgradeItem::new);

    private SimplestoragemanagerModItems() {
    }
}
