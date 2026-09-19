package com.teslicek.txmods.mixin;

import com.teslicek.txmods.zoom.ZoomClient;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public class ZoomCameraMixin {

    @Inject(method = "calculateFov(F)F", at = @At("RETURN"), cancellable = true)
    private void txmods$zoomHeldFov(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (!ZoomClient.isZoomActive()) {
            return;
        }

        cir.setReturnValue(ZoomClient.ZOOM_HOLD_FOV);
    }
}
