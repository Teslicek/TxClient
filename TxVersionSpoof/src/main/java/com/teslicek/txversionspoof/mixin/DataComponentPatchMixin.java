package com.teslicek.txversionspoof.mixin;

import com.teslicek.txversionspoof.legacy.LegacyPatchCodec;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DataComponentPatch.class)
public abstract class DataComponentPatchMixin {

    @Shadow
    @Final
    @Mutable
    public static StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> STREAM_CODEC;

    @Shadow
    @Final
    @Mutable
    public static StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> DELIMITED_STREAM_CODEC;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void txversionspoof$legacyAwareCodecs(CallbackInfo ci) {
        STREAM_CODEC           = new LegacyPatchCodec(STREAM_CODEC, false);
        DELIMITED_STREAM_CODEC = new LegacyPatchCodec(DELIMITED_STREAM_CODEC, true);
    }
}
