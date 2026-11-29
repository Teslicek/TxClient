package com.teslicek.txmods.voicechat;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.resources.Identifier;

public record VoicePayload(Identifier id, byte[] data) implements CustomPacketPayload {

    @Override
    public Type<VoicePayload> type() {
        return new Type<>(this.id);
    }

    public static <B extends FriendlyByteBuf> StreamCodec<B, CustomPacketPayload> codec(Identifier id, int maxSize) {
        return StreamCodec.of((buf, payload) -> buf.writeBytes(outgoing(id, payload).data()), buf -> incoming(id, buf, maxSize));
    }

    private static VoicePayload outgoing(Identifier id, CustomPacketPayload payload) {
        if (!(payload instanceof VoicePayload voice))
            throw new IllegalStateException("TxMods voice chat cannot write the payload " + payload + " on channel " + id);

        return voice;
    }

    private static CustomPacketPayload incoming(Identifier id, FriendlyByteBuf buf, int maxSize) {
        int length = buf.readableBytes();

        if (length > maxSize)
            throw new IllegalArgumentException("Payload may not be larger than " + maxSize + " bytes");

        if (!VoiceChat.receives(id)) {
            buf.skipBytes(length);

            return new DiscardedPayload(id);
        }

        byte[] data = new byte[length];

        buf.readBytes(data);

        return new VoicePayload(id, data);
    }
}
