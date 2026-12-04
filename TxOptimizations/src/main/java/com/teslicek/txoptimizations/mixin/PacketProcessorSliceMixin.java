package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.teslicek.txoptimizations.RenderThreadStack;
import com.teslicek.txoptimizations.WorkSlice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.PacketProcessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PacketProcessor.class)
public abstract class PacketProcessorSliceMixin {

    @Unique
    private final WorkSlice txoptimizations$slice = new WorkSlice(1_000_000L);

    @Inject(method = "processQueuedPackets", at = @At("HEAD"), require = 1)
    private void txoptimizations$beginSlice(CallbackInfo ci) {
        this.txoptimizations$slice.begin();
    }

    @ModifyExpressionValue(method = "processQueuedPackets", at = @At(value = "INVOKE", target = "Ljava/util/Queue;isEmpty()Z"), require = 1)
    private boolean txoptimizations$continueNextFrame(boolean empty) {
        return empty || RenderThreadStack.isMain() && txoptimizations$isConnected() && this.txoptimizations$slice.isOver();
    }

    @Unique
    private static boolean txoptimizations$isConnected() {
        ClientPacketListener listener = Minecraft.getInstance().getConnection();

        return listener != null && listener.getConnection().isConnected();
    }
}
