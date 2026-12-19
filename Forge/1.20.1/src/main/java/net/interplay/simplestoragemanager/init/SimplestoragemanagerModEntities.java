package net.interplay.simplestoragemanager.init;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.entity.PinnedTerminalEntity;

public final class SimplestoragemanagerModEntities {
    public static final DeferredRegister<EntityType<?>> REGISTRY =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, SimplestoragemanagerMod.MODID);

    public static final RegistryObject<EntityType<PinnedTerminalEntity>> PINNED_TERMINAL = REGISTRY.register(
            "pinned_terminal", () -> EntityType.Builder.<PinnedTerminalEntity>of(PinnedTerminalEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(10).updateInterval(10)
                    .build(SimplestoragemanagerMod.MODID + ":pinned_terminal"));

    private SimplestoragemanagerModEntities() {}
}
