package com.teslicek.txmods.mixin;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapRenderStateExtractor.class)
public class AntiDarknessLightmapMixin {

    @Inject(method = "extract", at = @At("TAIL"))
    private void txmods$clearDarknessScale(LightmapRenderState renderState, float partialTick, CallbackInfo ci) {
        if (!TxModsConfig.enabled(Tweak.ANTI_DARKNESS))
            return;

        renderState.darknessEffectScale = 0.0F;
    }
}
