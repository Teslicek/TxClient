package com.teslicek.txmods.mixin;

import com.teslicek.txmods.voicechat.VoicePayload;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.network.protocol.common.custom.CustomPacketPayload$1")
public abstract class CustomPayloadEncoderMixin {

    @Inject(method = "encode(Lnet/minecraft/network/FriendlyByteBuf;Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V", at = @At("HEAD"), cancellable = true)
    private void txmods$writeVoiceChatPayload(FriendlyByteBuf output, CustomPacketPayload payload, CallbackInfo info) {
        if (!(payload instanceof VoicePayload voice))
            return;

        output.writeIdentifier(voice.id());
        output.writeBytes(voice.data());
        info.cancel();
    }
}
