package com.teslicek.txversionspoof.legacy;

import com.teslicek.txversionspoof.LegacyRegistryAccess;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

public final class LegacyPatchCodec implements StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> {

    private final StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> current;
    private final boolean                                                  delimited;

    public LegacyPatchCodec(StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> current, boolean delimited) {
        this.current   = current;
        this.delimited = delimited;
    }

    @Override
    public DataComponentPatch decode(RegistryFriendlyByteBuf input) {
        return LegacyRegistryAccess.isLegacy(input) ? LegacyComponents.decodePatch(input, this.delimited) : this.current.decode(input);
    }

    @Override
    public void encode(RegistryFriendlyByteBuf output, DataComponentPatch patch) {
        if (LegacyRegistryAccess.isLegacy(output))
            LegacyComponents.encodePatch(output, patch, this.delimited);
        else
            this.current.encode(output, patch);
    }
}
