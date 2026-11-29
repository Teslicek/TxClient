package com.teslicek.txmods.mixin;

import com.teslicek.txmods.serverlist.ConcurrentSrvRedirectHandler;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;
import net.minecraft.client.multiplayer.resolver.ServerRedirectHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ServerNameResolver.class)
public abstract class ServerNameResolverConcurrentSrvMixin {

    @Redirect(method = "<clinit>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/resolver/ServerRedirectHandler;createDnsSrvRedirectHandler()Lnet/minecraft/client/multiplayer/resolver/ServerRedirectHandler;"))
    private static ServerRedirectHandler txmods$concurrentSrvLookups() {
        return new ConcurrentSrvRedirectHandler();
    }
}
