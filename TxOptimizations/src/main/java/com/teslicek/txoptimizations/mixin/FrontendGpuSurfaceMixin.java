package com.teslicek.txoptimizations.mixin;

import com.mojang.renderpearl.frontend.FrontendGpuSurface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FrontendGpuSurface.class)
public abstract class FrontendGpuSurfaceMixin {

    @Shadow
    private boolean hasImageAcquired;

    @Shadow
    private boolean hasBlittedTexture;

    @Inject(method = {"configure", "close"}, at = @At("HEAD"))
    private void txoptimizations$dropEarlyImage(CallbackInfo ci) {
        if (!this.hasBlittedTexture)
            this.hasImageAcquired = false;
    }
}
