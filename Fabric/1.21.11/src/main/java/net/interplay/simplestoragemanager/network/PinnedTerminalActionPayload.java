package net.interplay.simplestoragemanager.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;

/** C2S request for Shift+Delete pin/unpin; the server performs its own raycast and validation. */
public record PinnedTerminalActionPayload(byte hand) implements CustomPacketPayload {
    public static final Type<PinnedTerminalActionPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(SimplestoragemanagerMod.MODID, "pinned_terminal_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PinnedTerminalActionPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.BYTE, PinnedTerminalActionPayload::hand, PinnedTerminalActionPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
