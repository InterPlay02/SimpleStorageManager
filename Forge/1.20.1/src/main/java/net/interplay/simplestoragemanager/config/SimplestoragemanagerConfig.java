package net.interplay.simplestoragemanager.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class SimplestoragemanagerConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue PROTECT_CONNECTED_INVENTORIES =
            BUILDER.comment("Allow each connected inventory to be linked to only one terminal.")
                    .define("protectConnectedInventories", false);

    public static final ForgeConfigSpec.IntValue SCROLL_SPEED =
            BUILDER.comment("Scroll speed of the terminal main area scrollbar (pixels per mouse wheel tick).")
                    .defineInRange("scrollSpeed", 27, 1, 500);

    public static final ForgeConfigSpec SERVER_SPEC = BUILDER.build();

    private SimplestoragemanagerConfig() {
    }
}
