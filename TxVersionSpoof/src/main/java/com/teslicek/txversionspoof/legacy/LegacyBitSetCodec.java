package com.teslicek.txversionspoof.legacy;

import com.teslicek.txversionspoof.LegacyRegistryAccess;
import io.netty.buffer.ByteBuf;
import java.util.BitSet;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public final class LegacyBitSetCodec implements StreamCodec<ByteBuf, BitSet> {

    public static final LegacyBitSetCodec INSTANCE = new LegacyBitSetCodec();

    private LegacyBitSetCodec() {
    }

    @Override
    public BitSet decode(ByteBuf input) {
        return LegacyRegistryAccess.isLegacy(input) ? BitSet.valueOf(FriendlyByteBuf.readLongArray(input)) : ByteBufCodecs.BIT_SET.decode(input);
    }

    @Override
    public void encode(ByteBuf output, BitSet value) {
        if (LegacyRegistryAccess.isLegacy(output))
            FriendlyByteBuf.writeLongArray(output, value.toLongArray());
        else
            ByteBufCodecs.BIT_SET.encode(output, value);
    }
}
