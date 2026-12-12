package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.teslicek.txoptimizations.SkyFarPlane;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(SkyRenderer.class)
public abstract class SkyRendererFarPlaneMixin {

    @WrapOperation(method = {"renderSkyDisc", "renderSunriseAndSunset", "renderStars", "drawCelestialBody", "renderEndSky", "renderSkyOccluder"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/pipeline/RenderPipelines;sky(Lnet/minecraft/client/renderer/pipeline/RenderPipelines$SkyParameters;)Lcom/mojang/blaze3d/pipeline/RenderPipeline;"), require = 6)
    private RenderPipeline txoptimizations$farSky(RenderPipelines.SkyParameters parameters, Operation<RenderPipeline> original) {
        return SkyFarPlane.pipeline(parameters.element(), original.call(parameters));
    }

    @ModifyArg(method = "renderSkyOccluder", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;draw(IIII)V"), index = 0)
    private int txoptimizations$capVertices(int vertices) {
        return SkyFarPlane.occluderVertices(vertices);
    }
}
