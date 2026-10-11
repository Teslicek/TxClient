package com.teslicek.txmods.mixin;

import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Connection.class)
public interface ConnectionFlushQueueInvoker {

    @Invoker("flushQueue")
    void txmods$flushQueue();
}
