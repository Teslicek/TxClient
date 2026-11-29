package com.teslicek.txmods.mixin;

import io.netty.channel.Channel;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Connection.class)
public interface ConnectionAccess {

    @Invoker("flushQueue")
    void txmods$flushQueue();

    @Accessor("channel")
    Channel txmods$channel();
}
