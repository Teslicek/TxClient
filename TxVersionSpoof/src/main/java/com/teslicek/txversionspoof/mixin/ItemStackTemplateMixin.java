package com.teslicek.txversionspoof.mixin;

import com.teslicek.txversionspoof.legacy.LegacyItems;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStackTemplate.class)
public abstract class ItemStackTemplateMixin {

    @Shadow
    @Final
    @Mutable
    public static StreamCodec<RegistryFriendlyByteBuf, ItemStackTemplate> STREAM_CODEC;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void txversionspoof$legacyAwareCodec(CallbackInfo ci) {
        STREAM_CODEC = LegacyItems.template(STREAM_CODEC);
    }
}
