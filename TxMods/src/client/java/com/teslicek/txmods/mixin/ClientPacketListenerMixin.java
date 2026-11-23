package com.teslicek.txmods.mixin;

import com.teslicek.txmods.pingequalizer.PingEqualizer;
import net.minecraft.client.multiplayer.ClientPacketListener;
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
}
