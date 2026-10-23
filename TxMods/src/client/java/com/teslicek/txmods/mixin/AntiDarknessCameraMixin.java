package com.teslicek.txmods.mixin;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public class AntiDarknessCameraMixin {

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void txmods$allowSkyWithBlindness(CameraRenderState renderState, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (!TxModsConfig.enabled(Tweak.ANTI_DARKNESS))
            return;

        renderState.entityRenderState.doesMobEffectBlockSky = false;
    }
}
