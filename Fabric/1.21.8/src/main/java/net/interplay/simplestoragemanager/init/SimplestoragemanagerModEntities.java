package net.interplay.simplestoragemanager.init;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.entity.PinnedTerminalEntity;

public final class SimplestoragemanagerModEntities {
    private static final ResourceLocation PINNED_ID = ResourceLocation.fromNamespaceAndPath(
            SimplestoragemanagerMod.MODID, "pinned_terminal");
    public static final EntityType<PinnedTerminalEntity> PINNED_TERMINAL = EntityType.Builder
            .<PinnedTerminalEntity>of(PinnedTerminalEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F).clientTrackingRange(10).updateInterval(10)
            .build(ResourceKey.create(Registries.ENTITY_TYPE, PINNED_ID));

    private SimplestoragemanagerModEntities() {}

    public static void register() {
        Registry.register(BuiltInRegistries.ENTITY_TYPE, PINNED_ID, PINNED_TERMINAL);
    }
}
