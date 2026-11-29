package com.teslicek.txmods.mixin;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.teslicek.txmods.freecam.Freecam;
import com.teslicek.txmods.zoom.ZoomClient;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class HideHandMixin {

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void txmods$hideHandInFreecamOrZoom(CameraRenderState cameraState, PlayerRenderState playerState, GpuTextureView colorTarget, CallbackInfo ci) {
        if (Freecam.isActive() || ZoomClient.isZoomActive())
            ci.cancel();
    }
}
