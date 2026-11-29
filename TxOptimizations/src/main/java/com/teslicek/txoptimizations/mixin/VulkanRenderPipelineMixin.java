package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPipeline;
import com.teslicek.txoptimizations.DepthBounds;
import com.teslicek.txoptimizations.PipelineLayoutKey;
import com.teslicek.txoptimizations.PipelineLayouts;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.lwjgl.vulkan.VkPipelineDepthStencilStateCreateInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VulkanRenderPipeline.class)
public abstract class VulkanRenderPipelineMixin implements PipelineLayoutKey {

    @WrapOperation(method = "compile", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkPipelineDepthStencilStateCreateInfo;depthCompareOp(I)Lorg/lwjgl/vulkan/VkPipelineDepthStencilStateCreateInfo;"))
    private static VkPipelineDepthStencilStateCreateInfo txoptimizations$keepToFarPlane(VkPipelineDepthStencilStateCreateInfo state, int compareOp, Operation<VkPipelineDepthStencilStateCreateInfo> original, @Local(argsOnly = true) BackendRenderPipeline.CreateInfo info) {
        VkPipelineDepthStencilStateCreateInfo result = original.call(state, compareOp);

        if (!DepthBounds.farOnly(info.name()))
            return result;

        return result.depthBoundsTestEnable(true).minDepthBounds(DepthBounds.FAR).maxDepthBounds(DepthBounds.FAR);
    }

    @Unique
    private static final Map<List<?>, Integer> STATE_FREE_KEYS = new ConcurrentHashMap<>();

    @Unique
    private static final AtomicInteger NEXT_STATE_FREE_KEY = new AtomicInteger();

    @Unique
    private long txoptimizations$layoutKey;

    @Unique
    private int txoptimizations$stateFreeKey;

    @Inject(method = "compile", at = @At("RETURN"))
    private static void txoptimizations$keyLayout(VulkanDevice device, BackendRenderPipeline.CreateInfo createInfo, CallbackInfoReturnable<VulkanRenderPipeline> cir) {
        PipelineLayoutKey pipeline  = (PipelineLayoutKey) (Object) cir.getReturnValue();
        long              layoutKey = PipelineLayouts.key(createInfo.uniforms(), createInfo.pushConstantsSize());

        pipeline.txoptimizations$setLayoutKey(layoutKey);
        pipeline.txoptimizations$setStateFreeKey(txoptimizations$stateFreeKey(createInfo, layoutKey));
    }

    @Unique
    private static int txoptimizations$stateFreeKey(BackendRenderPipeline.CreateInfo info, long layoutKey) {
        DepthStencilState depth   = info.depthStencilState();
        List<?>           shaders = info.shaders().stream().map(shader -> List.of(shader.module().type(), shader.entryPoint(), shader.module().spv().hashCode())).toList();
        List<GpuFormat>   formats = info.colorTargetStates().stream().map(state -> state == null ? null : state.format()).toList();
        List<Float>       bias    = depth == null ? List.of(0.0F, 0.0F) : List.of(depth.depthBiasConstant(), depth.depthBiasScaleFactor());
        List<?>           key     = List.of(shaders, info.vertexBuffers(), info.attribBindings(), formats, bias, layoutKey, DepthBounds.farOnly(info.name()));

        return STATE_FREE_KEYS.computeIfAbsent(key, ignored -> NEXT_STATE_FREE_KEY.incrementAndGet());
    }

    @Override
    public long txoptimizations$layoutKey() {
        if (this.txoptimizations$layoutKey == 0L)
            throw new IllegalStateException("Pipeline was created without its layout key");

        return this.txoptimizations$layoutKey;
    }

    @Override
    public void txoptimizations$setLayoutKey(long key) {
        this.txoptimizations$layoutKey = key;
    }

    @Override
    public int txoptimizations$stateFreeKey() {
        if (this.txoptimizations$stateFreeKey == 0)
            throw new IllegalStateException("Pipeline was created without its state free key");

        return this.txoptimizations$stateFreeKey;
    }

    @Override
    public void txoptimizations$setStateFreeKey(int key) {
        this.txoptimizations$stateFreeKey = key;
    }
}
