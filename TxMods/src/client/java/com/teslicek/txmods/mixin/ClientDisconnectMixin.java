package com.teslicek.txmods.mixin;

import com.teslicek.txmods.ClientEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.network.DisconnectionDetails;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientCommonPacketListenerImpl.class, ClientHandshakePacketListenerImpl.class})
public abstract class ClientDisconnectMixin {

    @Inject(method = "onDisconnect", at = @At("RETURN"))
    private void txmods$disconnected(DisconnectionDetails details, CallbackInfo info) {
        ClientEvents.disconnected(Minecraft.getInstance());
    }
}
