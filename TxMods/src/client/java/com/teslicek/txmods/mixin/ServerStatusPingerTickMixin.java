package com.teslicek.txmods.mixin;

import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ServerStatusPinger.class)
public abstract class ServerStatusPingerTickMixin {

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;tick()V"))
    private void txmods$sendQueuedOnly(Connection connection) {
        ((ConnectionFlushQueueInvoker) connection).txmods$flushQueue();
    }
}
