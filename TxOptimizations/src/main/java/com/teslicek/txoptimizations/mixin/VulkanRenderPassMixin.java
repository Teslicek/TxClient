package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPipeline;
import com.teslicek.txoptimizations.DynamicStateCache;
import com.teslicek.txoptimizations.PipelineLayoutKey;
import com.teslicek.txoptimizations.gpu.GpuPassProfiler;
import com.teslicek.txoptimizations.gpu.ProfileCounters;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceList;
import java.util.Arrays;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanRenderPass.class)
public abstract class VulkanRenderPassMixin {

    @Shadow
    protected VulkanRenderPipeline pipeline;

    @Inject(method = "setPipeline", at = @At("HEAD"))
    private void txoptimizations$countStateOnlyChange(BackendRenderPipeline next, CallbackInfo ci) {
        if (!GpuPassProfiler.isRecording())
            return;

        VulkanRenderPipeline previous = this.pipeline;

        if (previous == null || previous == next)
            return;

        if (((PipelineLayoutKey) (Object) previous).txoptimizations$stateFreeKey() == ((PipelineLayoutKey) next).txoptimizations$stateFreeKey())
            ProfileCounters.countStateOnlyPipelineChange();
    }

    @WrapWithCondition(method = "setPipeline", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkCmdBindPipeline(Lorg/lwjgl/vulkan/VkCommandBuffer;IJ)V"))
    private boolean txoptimizations$bindChangedPipeline(VkCommandBuffer commandBuffer, int bindPoint, long pipeline) {
        if (!DynamicStateCache.changesPipeline(commandBuffer.address(), pipeline))
            return false;

        ProfileCounters.countPipelineBind();

        return true;
    }

    @WrapWithCondition(method = "setPipeline", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/ReferenceList;clear()V"))
    private boolean txoptimizations$clearWithResize(ReferenceList<Object> uniforms) {
        if (!(uniforms instanceof ReferenceArrayList<Object>))
            throw new IllegalStateException("Render pass uniforms are a " + uniforms.getClass().getName() + ", not a ReferenceArrayList");

        return false;
    }

    @Redirect(method = "setPipeline", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/ReferenceList;size(I)V"))
    private void txoptimizations$resizeEmpty(ReferenceList<Object> uniforms, int size) {
        ReferenceArrayList<Object> list = (ReferenceArrayList<Object>) uniforms;

        Arrays.fill(list.elements(), 0, Math.min(list.size(), size), null);
        list.size(size);
    }
}
