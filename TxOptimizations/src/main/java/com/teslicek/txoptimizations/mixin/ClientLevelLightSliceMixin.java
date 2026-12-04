package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teslicek.txoptimizations.WorkSlice;
import java.util.Deque;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelLightSliceMixin {

    @Unique
    private final WorkSlice txoptimizations$lightSlice = new WorkSlice(600_000L);

    @Inject(method = "pollLightUpdates", at = @At("HEAD"), require = 1)
    private void txoptimizations$beginLightSlice(CallbackInfo ci) {
        this.txoptimizations$lightSlice.begin();
    }

    @WrapOperation(method = "pollLightUpdates", at = @At(value = "INVOKE", target = "Ljava/util/Deque;poll()Ljava/lang/Object;"), require = 1)
    private Object txoptimizations$continueNextFrame(Deque<Runnable> queue, Operation<Object> original) {
        if (queue.isEmpty() || this.txoptimizations$lightSlice.isOver())
            return null;

        return original.call(queue);
    }
}
