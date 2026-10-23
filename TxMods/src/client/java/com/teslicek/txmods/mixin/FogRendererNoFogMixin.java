package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.client.renderer.fog.environment.FogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public class FogRendererNoFogMixin {

    @Inject(method = "setupFog", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/fog/environment/FogEnvironment;setupFog(Lnet/minecraft/client/renderer/fog/FogData;Lnet/minecraft/client/Camera;Lnet/minecraft/client/multiplayer/ClientLevel;FLnet/minecraft/client/DeltaTracker;)V"))
    private void txmods$noteAtmosphericFog(CallbackInfoReturnable<FogData> cir, @Local FogEnvironment environment, @Share("atmospheric") LocalBooleanRef atmospheric) {
        atmospheric.set(environment instanceof AtmosphericFogEnvironment);
    }

    @Inject(method = "setupFog", at = @At("RETURN"))
    private void txmods$removeAtmosphericFog(CallbackInfoReturnable<FogData> cir, @Share("atmospheric") LocalBooleanRef atmospheric) {
        if (!TxModsConfig.enabled(Tweak.NO_FOG) || !atmospheric.get() || Minecraft.getInstance().gui.hud.getBossOverlay().shouldCreateWorldFog())
            return;

        FogData fog = cir.getReturnValue();

        fog.environmentalStart  = Float.MAX_VALUE;
        fog.environmentalEnd    = Float.MAX_VALUE;
        fog.renderDistanceStart = Float.MAX_VALUE;
        fog.renderDistanceEnd   = Float.MAX_VALUE;
    }
}
