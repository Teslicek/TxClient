package com.teslicek.txmods.mixin;

import com.teslicek.txmods.ReconfigFreeze;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftSkipRenderMixin {

    @Inject(method = "renderFrame(Z)V", at = @At("HEAD"), cancellable = true)
    private void txmods$freezeDuringReconfig(boolean advanceGameTime, CallbackInfo ci) {
        if (ReconfigFreeze.shouldFreeze())
            ci.cancel();
    }
}
