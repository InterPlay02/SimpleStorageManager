package net.interplay.simplestoragemanager.init;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.entity.PinnedTerminalEntity;

public final class SimplestoragemanagerModEntities {
    public static final DeferredRegister<EntityType<?>> REGISTRY =
            DeferredRegister.create(Registries.ENTITY_TYPE, SimplestoragemanagerMod.MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<PinnedTerminalEntity>> PINNED_TERMINAL = REGISTRY.register(
            "pinned_terminal", () -> EntityType.Builder.<PinnedTerminalEntity>of(PinnedTerminalEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(10).updateInterval(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE,
                            Identifier.fromNamespaceAndPath(SimplestoragemanagerMod.MODID, "pinned_terminal"))));
    private SimplestoragemanagerModEntities() {}
}
