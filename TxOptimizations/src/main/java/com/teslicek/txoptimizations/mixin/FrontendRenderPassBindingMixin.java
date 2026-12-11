package com.teslicek.txoptimizations.mixin;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.device.DeviceLimits;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.frontend.FrontendGpuDevice;
import com.mojang.renderpearl.frontend.FrontendRenderPass;
import com.mojang.renderpearl.frontend.FrontendRenderPipeline;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import com.teslicek.txoptimizations.PipelineUniforms;
import com.teslicek.txoptimizations.TextureUniformBinding;
import com.teslicek.txoptimizations.UniformIds;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FrontendRenderPass.class, priority = 999)
public abstract class FrontendRenderPassBindingMixin implements TextureUniformBinding {

    @Shadow
    private FrontendRenderPipeline boundPipeline;

    @Shadow
    @Final
    private GpuBufferSlice[] vertexBuffers;

    @Shadow
    protected GpuBuffer indexBuffer;

    @Shadow
    @Final
    private RenderPassBackend backend;

    @Shadow
    @Final
    private FrontendGpuDevice device;

    @Shadow
    @Final
    private List<GpuTexture> attachmentTextures;

    @Shadow
    private boolean constantsPushed;

    @Shadow
    @Final
    private DeviceLimits deviceLimits;

    @Unique
    private IndexType txoptimizations$indexType;

    @Unique
    private long txoptimizations$uniformAlignmentMask;

    @Unique
    private Object[] txoptimizations$values;

    @Shadow
    public abstract RenderPassLayout.Subpass activeSubpass();

    @Inject(method = "<init>", at = @At("RETURN"))
    private void txoptimizations$prepareUniforms(CallbackInfo ci) {
        int alignment = this.deviceLimits.minUniformOffsetAlignment();

        if (Integer.bitCount(alignment) != 1)
            throw new IllegalStateException("The device's minimum uniform buffer offset alignment " + alignment + " is not a power of two");

        if (this.device.strictValidation)
            throw new IllegalStateException("Strict render pass validation reads the uniform map, which TxOptimizations replaces with uniform ids");

        this.txoptimizations$uniformAlignmentMask = alignment - 1L;
        this.txoptimizations$values               = new Object[UniformIds.count()];
    }

    @Overwrite
    public void setPipeline(CompiledRenderPipeline pipeline) {
        if (pipeline == this.boundPipeline)
            return;

        if (!(pipeline instanceof FrontendRenderPipeline frontendPipeline))
            throw new IllegalArgumentException("Pipeline must be instance of FrontendCompiledRenderPipeline");

        RenderPassLayout.Subpass expectedSubpass = frontendPipeline.subpass();
        RenderPassLayout.Subpass activeSubpass   = this.activeSubpass();

        if (!expectedSubpass.equals(activeSubpass)) {
            if (expectedSubpass.index() != activeSubpass.index())
                throw new IllegalStateException("Pipeline's subpass index " + expectedSubpass.index() + " does not match the active subpass's index " + activeSubpass.index());

            throw new IllegalArgumentException(String.format(Locale.ROOT, "Pipeline was compiled for Subpass '%s' from RenderPassLayout '%s' which is not compatible with active Subpass '%s' from RenderPassLayout %s'", expectedSubpass.name(), expectedSubpass.renderPassLayout().name(), activeSubpass.name(), activeSubpass.renderPassLayout().name()));
        }

        this.boundPipeline = frontendPipeline;
        this.backend.setPipeline(frontendPipeline.backendRenderPipeline());

        PipelineUniforms.Layout layout = ((PipelineUniforms) (Object) frontendPipeline).txoptimizations$uniformLayout();
        int[]                   ids    = layout.ids();
        int[]                   slots  = layout.slots();
        Object[]                values = this.txoptimizations$values;

        for (int index = 0; index < ids.length; index ++) {
            int id = ids[index];

            if (id >= values.length)
                continue;

            Object value = values[id];

            if (value != null)
                this.backend.setUniform(slots[index], value);
        }

        this.constantsPushed = false;
    }

    @Override
    public void txoptimizations$setTexture(int id, TextureViewAndSampler binding) {
        if (id < this.txoptimizations$values.length && this.txoptimizations$values[id] == binding)
            return;

        this.txoptimizations$setUniform(id, binding);
    }

    @Overwrite
    public void setUniform(String name, GpuTextureView textureView, GpuSampler sampler) {
        int id = UniformIds.id(name);

        if (textureView != null && sampler != null) {
            if (id < this.txoptimizations$values.length && this.txoptimizations$values[id] instanceof TextureViewAndSampler bound && bound.view() == textureView && bound.sampler() == sampler)
                return;

            this.txoptimizations$setUniform(id, new TextureViewAndSampler(textureView, sampler));

            return;
        }

        if (textureView != null || sampler != null)
            throw new IllegalArgumentException("textureView and sampler must both or neither be null");

        this.txoptimizations$setUniform(id, null);
    }

    @Overwrite
    public void setUniform(String name, GpuBufferSlice value) {
        this.txoptimizations$setUniform(UniformIds.id(name), value);
    }

    @Overwrite
    private void setUniform(String name, Object value) {
        this.txoptimizations$setUniform(UniformIds.id(name), value);
    }

    @Override
    public void txoptimizations$setUniform(int id, @Nullable Object value) {
        if (id < 0)
            throw new IllegalArgumentException("Uniform id " + id + " is negative");

        if (value instanceof GpuBufferSlice slice && slice.offset() > 0L && (slice.offset() & this.txoptimizations$uniformAlignmentMask) != 0L)
            throw new IllegalArgumentException("Uniform buffer offset must be aligned to " + (this.txoptimizations$uniformAlignmentMask + 1L));

        if (value instanceof TextureViewAndSampler binding && this.attachmentTextures.contains(binding.view().texture()))
            throw new IllegalArgumentException("Texture that is a RenderPass attachment cannot be bound as a sampled texture");

        Object[] values = this.txoptimizations$values;

        if (id >= values.length) {
            int registered = UniformIds.count();

            if (id >= registered)
                throw new IllegalArgumentException("Uniform id " + id + " was never registered, only " + registered + " are");

            values                      = Arrays.copyOf(values, registered);
            this.txoptimizations$values = values;
        }

        Object previous = values[id];

        values[id] = value;

        if (value != null && value.equals(previous))
            return;

        if (this.boundPipeline == null)
            return;

        int slot = ((PipelineUniforms) (Object) this.boundPipeline).txoptimizations$uniformLayout().slotOf(id);

        if (slot != PipelineUniforms.NO_SLOT)
            this.backend.setUniform(slot, value);
    }

    @Overwrite
    public void setVertexBuffer(int slot, GpuBufferSlice vertexBuffer) {
        if (vertexBuffer != null && slot >= 0 && slot < this.vertexBuffers.length && vertexBuffer.equals(this.vertexBuffers[slot]) && !vertexBuffer.buffer().isClosed())
            return;

        if (slot < 0 || slot >= CompiledRenderPipeline.CreateInfo.MAX_VERTEX_BUFFERS)
            throw new IllegalArgumentException("Vertex buffer slot is out of range: " + slot);

        if (vertexBuffer != null && vertexBuffer.buffer().isClosed())
            throw new IllegalStateException("Vertex buffer at slot " + slot + " has been closed!");

        if (vertexBuffer != null && (vertexBuffer.buffer().usage() & GpuBuffer.USAGE_VERTEX) == 0)
            throw new IllegalStateException("Vertex buffer at slot " + slot + " doesn't have GpuBuffer.USAGE_VERTEX flag!");

        this.vertexBuffers[slot] = vertexBuffer;
        this.backend.setVertexBuffer(slot, vertexBuffer);
    }

    @Overwrite
    public void setIndexBuffer(GpuBuffer indexBuffer, IndexType indexType) {
        if (indexBuffer != null && indexBuffer == this.indexBuffer && indexType == this.txoptimizations$indexType && !indexBuffer.isClosed())
            return;

        this.txoptimizations$indexType = indexType;
        this.indexBuffer               = indexBuffer;
        this.backend.setIndexBuffer(indexBuffer, indexType);
    }
}
