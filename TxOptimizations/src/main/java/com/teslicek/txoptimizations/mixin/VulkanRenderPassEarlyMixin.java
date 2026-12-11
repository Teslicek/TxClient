package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuSampler;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPipeline;
import com.mojang.renderpearl.backend.vulkan.VulkanUtils;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import com.teslicek.txoptimizations.DynamicStateCache;
import com.teslicek.txoptimizations.PipelineLayoutKey;
import com.teslicek.txoptimizations.TexelViewCache;
import it.unimi.dsi.fastutil.objects.ReferenceList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferViewCreateInfo;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkDescriptorImageInfo;
import org.lwjgl.vulkan.VkExtent2D;
import org.lwjgl.vulkan.VkOffset2D;
import org.lwjgl.vulkan.VkRect2D;
import org.lwjgl.vulkan.VkViewport;
import org.lwjgl.vulkan.VkWriteDescriptorSet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = VulkanRenderPass.class, priority = 999)
public abstract class VulkanRenderPassEarlyMixin {

    @WrapWithCondition(method = "setViewport", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkCmdSetViewport(Lorg/lwjgl/vulkan/VkCommandBuffer;ILorg/lwjgl/vulkan/VkViewport$Buffer;)V"))
    private boolean txoptimizations$setChangedViewport(VkCommandBuffer commandBuffer, int firstViewport, VkViewport.Buffer viewports) {
        VkViewport viewport = viewports.get(0);

        if (firstViewport != 0 || viewports.remaining() != 1 || viewport.minDepth() != 0.0F || viewport.maxDepth() != 1.0F)
            throw new IllegalStateException("Unexpected viewport layout");

        return DynamicStateCache.changesViewport(commandBuffer.address(), viewport.x(), viewport.y(), viewport.width(), viewport.height());
    }

    @Overwrite
    private static void setScissor(MemoryStack stack, VkCommandBuffer commandBuffer, int x, int y, int width, int height) {
        if (!DynamicStateCache.changesScissor(commandBuffer.address(), x, y, width, height))
            return;

        long scissor = stack.ncalloc(VkRect2D.ALIGNOF, 1, VkRect2D.SIZEOF);

        VkOffset2D.nx(scissor + VkRect2D.OFFSET, x);
        VkOffset2D.ny(scissor + VkRect2D.OFFSET, y);
        VkExtent2D.nwidth(scissor + VkRect2D.EXTENT, width);
        VkExtent2D.nheight(scissor + VkRect2D.EXTENT, height);
        VK10.nvkCmdSetScissor(commandBuffer, 0, 1, scissor);
    }

    @Unique
    private static final int UNIFORM_BUFFER_DESCRIPTOR = 6;

    @Unique
    private static final int IMAGE_SAMPLER_DESCRIPTOR = 1;

    @Unique
    private static final int TEXEL_BUFFER_DESCRIPTOR = 4;

    @Unique
    private static final int INPUT_ATTACHMENT_DESCRIPTOR = 10;

    @Unique
    private static final int GENERAL_LAYOUT = 1;

    @Shadow
    @Final
    private VulkanDevice device;

    @Shadow
    @Final
    private VulkanCommandEncoder encoder;

    @Shadow
    @Final
    private VkCommandBuffer commandBuffer;

    @Shadow
    protected VulkanRenderPipeline pipeline;

    @Shadow
    private boolean anyDescriptorDirty;

    @Shadow
    @Final
    protected ReferenceList<Object> uniforms;

    @Overwrite
    private void pushDescriptors() {
        if (!this.anyDescriptorDirty)
            return;

        VulkanRenderPipeline pipeline      = this.pipeline;
        long                 bufferAddress = this.commandBuffer.address();
        long                 layoutKey     = ((PipelineLayoutKey) (Object) pipeline).txoptimizations$layoutKey();

        if (DynamicStateCache.descriptorsBound(bufferAddress, layoutKey, this.uniforms)) {
            this.anyDescriptorDirty = false;
            return;
        }

        long                                            descriptorSet = ((VulkanCommandEncoderDescriptorInvoker) this.encoder).txoptimizations$allocateDescriptorSet(pipeline.descriptorSetLayout());
        List<CompiledRenderPipeline.CreateInfo.Uniform> uniforms      = pipeline.uniforms();
        int                                             count         = uniforms.size();

        try (MemoryStack stack = MemoryStack.stackPush()) {
            long writes = stack.ncalloc(VkWriteDescriptorSet.ALIGNOF, count, VkWriteDescriptorSet.SIZEOF);

            for (int index = 0; index < count; index ++) {
                CompiledRenderPipeline.CreateInfo.Uniform uniform = uniforms.get(index);
                long                                      write   = writes + (long) index * VkWriteDescriptorSet.SIZEOF;
                Object                                    value   = this.uniforms.get(uniform.binding());

                VkWriteDescriptorSet.nsType(write, VK10.VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET);
                VkWriteDescriptorSet.ndstBinding(write, uniform.binding());
                VkWriteDescriptorSet.ndstSet(write, descriptorSet);
                VkWriteDescriptorSet.ndstArrayElement(write, 0);
                VkWriteDescriptorSet.ndescriptorCount(write, 1);

                if (value == null)
                    throw new IllegalStateException("Missing uniform binding(" + uniform.binding() + ") should be a " + uniform.type());

                if (uniform.type() == UniformType.UNIFORM_BUFFER) {
                    GpuBufferSlice buffer = (GpuBufferSlice) value;
                    long           info   = stack.ncalloc(VkDescriptorBufferInfo.ALIGNOF, 1, VkDescriptorBufferInfo.SIZEOF);

                    VkDescriptorBufferInfo.nbuffer(info, ((VulkanGpuBuffer) buffer.buffer()).vkBuffer());
                    VkDescriptorBufferInfo.noffset(info, buffer.offset());
                    VkDescriptorBufferInfo.nrange(info, buffer.length());
                    VkWriteDescriptorSet.ndescriptorType(write, UNIFORM_BUFFER_DESCRIPTOR);
                    MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PBUFFERINFO, info);
                } else if (uniform.type() == UniformType.COMBINED_IMAGE_SAMPLER) {
                    TextureViewAndSampler binding = (TextureViewAndSampler) value;
                    long                  info    = stack.ncalloc(VkDescriptorImageInfo.ALIGNOF, 1, VkDescriptorImageInfo.SIZEOF);

                    VkDescriptorImageInfo.nsampler(info, ((VulkanGpuSampler) binding.sampler()).vkSampler());
                    VkDescriptorImageInfo.nimageView(info, ((VulkanGpuTextureView) binding.view()).vkImageView());
                    VkDescriptorImageInfo.nimageLayout(info, GENERAL_LAYOUT);
                    VkWriteDescriptorSet.ndescriptorType(write, IMAGE_SAMPLER_DESCRIPTOR);
                    MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PIMAGEINFO, info);
                } else if (uniform.type() == UniformType.TEXEL_BUFFER) {
                    long view = stack.ncalloc(Long.BYTES, 1, Long.BYTES);

                    MemoryUtil.memPutLong(view, this.txoptimizations$texelView(stack, (GpuBufferSlice) value, VulkanConst.toVk(uniform.gpuFormat())));
                    VkWriteDescriptorSet.ndescriptorType(write, TEXEL_BUFFER_DESCRIPTOR);
                    MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PTEXELBUFFERVIEW, view);
                } else if (uniform.type() == UniformType.INPUT_ATTACHMENT) {
                    long info = stack.ncalloc(VkDescriptorImageInfo.ALIGNOF, 1, VkDescriptorImageInfo.SIZEOF);

                    VkDescriptorImageInfo.nimageView(info, ((VulkanGpuTextureView) value).vkImageView());
                    VkDescriptorImageInfo.nimageLayout(info, GENERAL_LAYOUT);
                    VkWriteDescriptorSet.ndescriptorType(write, INPUT_ATTACHMENT_DESCRIPTOR);
                    MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PIMAGEINFO, info);
                } else {
                    throw new IllegalStateException("Unhandled uniform type " + uniform.type() + " at binding " + uniform.binding());
                }
            }

            long sets = stack.nmalloc(Long.BYTES, Long.BYTES);

            MemoryUtil.memPutLong(sets, descriptorSet);
            VK10.nvkUpdateDescriptorSets(this.device.vkDevice(), count, writes, 0, MemoryUtil.NULL);
            VK10.nvkCmdBindDescriptorSets(this.commandBuffer, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, pipeline.pipelineLayout(), 0, 1, sets, 0, MemoryUtil.NULL);
        }

        DynamicStateCache.recordDescriptors(bufferAddress, layoutKey, this.uniforms);
        this.anyDescriptorDirty = false;
    }

    @Unique
    private long txoptimizations$texelView(MemoryStack stack, GpuBufferSlice slice, int format) {
        VulkanGpuBuffer buffer = (VulkanGpuBuffer) slice.buffer();
        TexelViewCache  cache  = buffer instanceof VulkanGpuBuffer.Direct direct ? (TexelViewCache) direct : null;

        if (cache != null) {
            long cached = cache.txoptimizations$findTexelView(slice.offset(), slice.length(), format);

            if (cached != 0L)
                return cached;
        }

        long view;

        try (MemoryStack frame = stack.push()) {
            long info   = frame.ncalloc(VkBufferViewCreateInfo.ALIGNOF, 1, VkBufferViewCreateInfo.SIZEOF);
            long handle = frame.ncalloc(Long.BYTES, 1, Long.BYTES);

            VkBufferViewCreateInfo.nsType(info, VK10.VK_STRUCTURE_TYPE_BUFFER_VIEW_CREATE_INFO);
            VkBufferViewCreateInfo.nbuffer(info, buffer.vkBuffer());
            VkBufferViewCreateInfo.noffset(info, slice.offset());
            VkBufferViewCreateInfo.nrange(info, slice.length());
            VkBufferViewCreateInfo.nformat(info, format);
            VulkanUtils.crashIfFailure(this.device, VK10.nvkCreateBufferView(this.device.vkDevice(), info, MemoryUtil.NULL, handle), "Couldn't create buffer view for texel buffer");

            view = MemoryUtil.memGetLong(handle);
        }

        if (cache != null && cache.txoptimizations$storeTexelView(slice.offset(), slice.length(), format, view))
            return view;

        long destroyed = view;

        this.encoder.queueForDestroy(() -> VK10.vkDestroyBufferView(this.device.vkDevice(), destroyed, null));

        return view;
    }

    @Overwrite
    public void setVertexBuffer(int slot, @Nullable GpuBufferSlice vertexBuffer) {
        if (vertexBuffer == null)
            return;

        try (MemoryStack stack = MemoryStack.stackPush()) {
            long values = stack.nmalloc(Long.BYTES, 2 * Long.BYTES);

            MemoryUtil.memPutLong(values, ((VulkanGpuBuffer) vertexBuffer.buffer()).vkBuffer());
            MemoryUtil.memPutLong(values + Long.BYTES, vertexBuffer.offset());
            VK10.nvkCmdBindVertexBuffers(this.commandBuffer, slot, 1, values, values + Long.BYTES);
        }
    }
}
