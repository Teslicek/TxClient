package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.teslicek.txoptimizations.HeldMainPass;
import java.util.function.Supplier;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererSeeThroughMixin {

    @WrapOperation(method = "executeSeeThrough", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout;Lcom/mojang/renderpearl/api/textures/GpuTextureView;[Lcom/mojang/renderpearl/api/textures/GpuTextureView;)Lcom/mojang/renderpearl/api/commands/RenderPass;"))
    private RenderPass txoptimizations$continueMainPass(CommandEncoder encoder, Supplier<String> label, RenderPassLayout layout, GpuTextureView color, GpuTextureView[] others, Operation<RenderPass> original) {
        GpuTextureView depth = HeldMainPass.depthFor(encoder, layout, color, others);

        if (depth == null)
            return original.call(encoder, label, layout, color, others);

        return HeldMainPass.resume(encoder, label, color, depth);
    }
}
