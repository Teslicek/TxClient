package com.teslicek.txversionspoof.mixin;

import com.mojang.serialization.Codec;
import com.teslicek.txversionspoof.legacy.LegacyText;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ComponentSerialization.class)
public abstract class ComponentSerializationMixin {

    @Redirect(method = "<clinit>", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/codec/ByteBufCodecs;fromCodecWithRegistries(Lcom/mojang/serialization/Codec;)Lnet/minecraft/network/codec/StreamCodec;"))
    private static StreamCodec<RegistryFriendlyByteBuf, Component> txversionspoof$legacyAware(Codec<Component> codec) {
        return LegacyText.wrap(ByteBufCodecs.fromCodecWithRegistries(codec));
    }

    @Redirect(method = "<clinit>", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/codec/ByteBufCodecs;fromCodecWithRegistriesTrusted(Lcom/mojang/serialization/Codec;)Lnet/minecraft/network/codec/StreamCodec;"))
    private static StreamCodec<RegistryFriendlyByteBuf, Component> txversionspoof$legacyAwareTrusted(Codec<Component> codec) {
        return LegacyText.wrap(ByteBufCodecs.fromCodecWithRegistriesTrusted(codec));
    }
}
