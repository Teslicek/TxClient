package com.teslicek.txversionspoof.mixin;

import com.teslicek.txversionspoof.LegacyVersion;
import com.teslicek.txversionspoof.SpoofSettings;
import com.teslicek.txversionspoof.VersionSpoof;
import io.netty.channel.Channel;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Connection.class)
public abstract class ConnectionMixin {

    @Shadow
    private Channel channel;

    @Shadow
    public abstract boolean isMemoryConnection();

    @ModifyArg(method = "lambda$initiateServerboundConnection$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/handshake/ClientIntentionPacket;<init>(ILjava/lang/String;ILnet/minecraft/network/protocol/handshake/ClientIntent;)V"), index = 0)
    private int txversionspoof$announceLegacyProtocol(int protocol) {
        if (!SpoofSettings.enabled() || this.isMemoryConnection())
            return protocol;

        VersionSpoof.install(this.channel);

        return LegacyVersion.PROTOCOL;
    }
}
