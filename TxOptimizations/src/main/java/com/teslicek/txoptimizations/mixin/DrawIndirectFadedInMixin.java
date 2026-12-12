package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.teslicek.txoptimizations.FadedInDraws;
import com.teslicek.txoptimizations.FadedInTerrain;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.oit.OitStage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkSectionsToRender.DrawIndirect.class)
public abstract class DrawIndirectFadedInMixin implements FadedInDraws {

    @Unique
    private boolean txoptimizations$fadedIn;

    @Override
    public void txoptimizations$setFadedIn(boolean fadedIn) {
        this.txoptimizations$fadedIn = fadedIn;
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;pipeline(ZZZZLnet/minecraft/client/renderer/oit/OitStage;Z)Lcom/mojang/blaze3d/pipeline/RenderPipeline;"))
    private RenderPipeline txoptimizations$fadedInPipeline(ChunkSectionLayer layer, boolean improvedFog, boolean cloudsInFog, boolean multiDraw, boolean wireframe, OitStage oitStage, boolean checkWaterMask, Operation<RenderPipeline> original) {
        RenderPipeline vanilla = original.call(layer, improvedFog, cloudsInFog, multiDraw, wireframe, oitStage, checkWaterMask);

        return this.txoptimizations$fadedIn ? FadedInTerrain.pipeline(vanilla) : vanilla;
    }
}
