package com.teslicek.txversionspoof.rewrite;

import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;

final class Wire {

    private Wire() {
    }

    static int varInt(FriendlyByteBuf input, FriendlyByteBuf output) {
        int value = input.readVarInt();

        output.writeVarInt(value);

        return value;
    }

    static boolean bool(FriendlyByteBuf input, FriendlyByteBuf output) {
        boolean value = input.readBoolean();

        output.writeBoolean(value);

        return value;
    }

    static void bytes(FriendlyByteBuf input, FriendlyByteBuf output, int count) {
        output.writeBytes(input, count);
    }

    static void utf(FriendlyByteBuf input, FriendlyByteBuf output) {
        output.writeUtf(input.readUtf());
    }

    static void tag(FriendlyByteBuf input, FriendlyByteBuf output) {
        Tag tag = ByteBufCodecs.TRUSTED_TAG.decode(input);

        ByteBufCodecs.TRUSTED_TAG.encode(output, tag);
    }
}
