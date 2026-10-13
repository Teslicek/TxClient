package com.teslicek.txmovementfix.mixin;

import com.teslicek.txmovementfix.KnockbackRecorder;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerSendMixin {

    @Inject(method = "send", at = @At("HEAD"))
    private void txmovementfix$recordSent(Packet<?> packet, CallbackInfo ci) {
        KnockbackRecorder.onPacketSent(packet);
    }
}
