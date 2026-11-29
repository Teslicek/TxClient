package com.teslicek.txmods.mixin;

import com.teslicek.txmods.voicechat.VoiceChat;
import com.teslicek.txmods.voicechat.VoicePayload;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DiscardedPayload.class)
public abstract class DiscardedPayloadMixin {

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Inject(method = "codec", at = @At("HEAD"), cancellable = true)
    private static <T extends FriendlyByteBuf> void txmods$keepVoiceChatPayloads(Identifier id, int maxPayloadSize, CallbackInfoReturnable<StreamCodec<T, DiscardedPayload>> cir) {
        if (VoiceChat.claims(id))
            cir.setReturnValue((StreamCodec) VoicePayload.codec(id, maxPayloadSize));
    }
}
