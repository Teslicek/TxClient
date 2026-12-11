package com.teslicek.txversionspoof.mixin;

import java.util.function.Consumer;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ClientHandshakePacketListenerImpl.class)
public interface ClientHandshakePacketListenerImplAccessor {

    @Accessor("serverData")
    @Nullable ServerData txversionspoof$serverData();

    @Accessor("updateStatus")
    Consumer<Component> txversionspoof$updateStatus();

    @Invoker("authenticateServer")
    @Nullable Component txversionspoof$authenticateServer(String digest);
}
