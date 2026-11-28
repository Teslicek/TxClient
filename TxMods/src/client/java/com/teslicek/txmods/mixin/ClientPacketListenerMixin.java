package com.teslicek.txmods.mixin;

import com.teslicek.txmods.pingequalizer.PingEqualizer;
import com.teslicek.txmods.voicechat.VoiceChat;
import com.teslicek.txmods.voicechat.VoicePayload;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void txmods$equalizePing(CallbackInfo info) {
        PingEqualizer.tick((ClientPacketListener) (Object) this);
    }

    @Inject(method = "handlePongResponse", at = @At("HEAD"))
    private void txmods$measurePing(ClientboundPongResponsePacket packet, CallbackInfo info) {
        PingEqualizer.pong((ClientPacketListener) (Object) this, packet.time());
    }

    @Inject(method = "handleLogin", at = @At("TAIL"))
    private void txmods$requestVoiceChat(ClientboundLoginPacket packet, CallbackInfo info) {
        VoiceChat.onJoin((ClientPacketListener) (Object) this);
    }

    @Inject(method = "handleCustomPayload(Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V", at = @At("HEAD"), cancellable = true)
    private void txmods$receiveVoiceChat(CustomPacketPayload payload, CallbackInfo info) {
        if (!(payload instanceof VoicePayload voice))
            return;

        VoiceChat.receive(voice);
        info.cancel();
    }
}
