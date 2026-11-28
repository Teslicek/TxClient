package com.teslicek.txmods.mixin;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.freecam.Freecam;
import com.teslicek.txmods.voicechat.VoiceChat;
import com.teslicek.txmods.zoom.ZoomClient;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void txmods$allowSkyWithBlindness(CameraRenderState renderState, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (!TxModsConfig.enabled(Tweak.ANTI_DARKNESS))
            return;

        renderState.entityRenderState.doesMobEffectBlockSky = false;
    }

    @Inject(method = "calculateFov(F)F", at = @At("RETURN"), cancellable = true)
    private void txmods$zoomHeldFov(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (!ZoomClient.isZoomActive()) {
            return;
        }

        cir.setReturnValue(ZoomClient.ZOOM_HOLD_FOV);
    }

    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "update", at = @At("TAIL"))
    private void txmods$voiceChatListener(DeltaTracker deltaTracker, CallbackInfo ci) {
        VoiceChat.listen((Camera) (Object) this);
    }

    @Inject(method = "alignWithEntity(F)V", at = @At("TAIL"))
    private void txmods$freecamOverride(float partialTicks, CallbackInfo ci) {
        if (!Freecam.isActive())
            return;

        this.detached = true;
        this.setRotation(Freecam.getCamYaw(), Freecam.getCamPitch());
        this.setPosition(Freecam.getCamX(partialTicks), Freecam.getCamY(partialTicks), Freecam.getCamZ(partialTicks));
    }
}
