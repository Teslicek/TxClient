package com.teslicek.txversionspoof.mixin;

import com.teslicek.txversionspoof.legacy.LegacyParticles;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleTypes.class)
public abstract class ParticleTypesMixin {

    @Shadow
    @Final
    @Mutable
    public static StreamCodec<RegistryFriendlyByteBuf, ParticleOptions> STREAM_CODEC;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void txversionspoof$legacyAwareCodec(CallbackInfo ci) {
        STREAM_CODEC = LegacyParticles.wrap(STREAM_CODEC);
    }
}
