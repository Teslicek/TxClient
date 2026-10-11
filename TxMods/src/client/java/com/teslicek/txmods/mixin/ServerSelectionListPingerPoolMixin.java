package com.teslicek.txmods.mixin;

import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ServerSelectionList.class)
public abstract class ServerSelectionListPingerPoolMixin {

    @Unique
    private static final int PINGER_THREADS = 16;

    @ModifyArg(method = "<clinit>", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/ScheduledThreadPoolExecutor;<init>(ILjava/util/concurrent/ThreadFactory;)V"), index = 0)
    private static int txmods$morePingerThreads(int threads) {
        return PINGER_THREADS;
    }
}
