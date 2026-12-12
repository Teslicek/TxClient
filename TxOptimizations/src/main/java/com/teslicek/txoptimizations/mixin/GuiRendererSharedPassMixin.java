package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import com.teslicek.txoptimizations.HeldMainPass;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.RenderPassLayouts;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GuiRenderer.class)
public abstract class GuiRendererSharedPassMixin {

    @Shadow
    @Final
    private List<?> draws;

    @WrapOperation(method = "executeDrawRange", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout;Lcom/mojang/renderpearl/api/textures/GpuTextureView;[Lcom/mojang/renderpearl/api/textures/GpuTextureView;)Lcom/mojang/renderpearl/api/commands/RenderPass;"))
    private RenderPass txoptimizations$continueMainPass(CommandEncoder encoder, Supplier<String> label, RenderPassLayout layout, GpuTextureView color, GpuTextureView[] others, Operation<RenderPass> original, @Local(argsOnly = true, ordinal = 0) int startIndex, @Local(argsOnly = true, ordinal = 1) int endIndex) {
        GpuTextureView depth = layout == RenderPassLayouts.COLOR_ONLY && others.length == 0 && encoder instanceof FrontendCommandEncoder frontend && frontend.backend() instanceof HeldMainPass held ? held.txoptimizations$heldDepthFor(color) : null;

        if (depth == null || this.txoptimizations$usesDepth(startIndex, endIndex))
            return original.call(encoder, label, layout, color, others);

        RenderPassDescriptor.Builder builder = RenderPassDescriptor.builder(label, RenderPassLayouts.COLOR_DEPTH);

        builder.withAttachment(color);
        builder.withAttachment(depth);

        return encoder.createRenderPass(builder.build());
    }

    @Unique
    private boolean txoptimizations$usesDepth(int startIndex, int endIndex) {
        for (int index = startIndex; index < endIndex; index ++) {
            if (((GuiDrawAccessor) this.draws.get(index)).txoptimizations$pipeline().getDepthStencilState() != null)
                return true;
        }

        return false;
    }
}
