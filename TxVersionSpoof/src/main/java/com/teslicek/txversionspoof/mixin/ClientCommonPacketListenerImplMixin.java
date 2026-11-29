package com.teslicek.txversionspoof.mixin;

import com.teslicek.txversionspoof.LegacyPackShaders;
import com.teslicek.txversionspoof.VersionSpoof;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerImplMixin {

    @Shadow
    @Final
    protected Connection connection;

    @Inject(method = "handleResourcePackPush", at = @At("HEAD"))
    private void txversionspoof$rememberSpoofedPack(ClientboundResourcePackPushPacket packet, CallbackInfo info) {
        LegacyPackShaders.pushed(packet.id(), VersionSpoof.active(this.connection));
    }
}
