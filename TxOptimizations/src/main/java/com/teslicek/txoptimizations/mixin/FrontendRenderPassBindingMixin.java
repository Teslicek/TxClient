package com.teslicek.txoptimizations.mixin;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.device.DeviceLimits;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.frontend.FrontendGpuDevice;
import com.mojang.renderpearl.frontend.FrontendRenderPass;
import com.mojang.renderpearl.frontend.FrontendRenderPipeline;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import com.teslicek.txoptimizations.HiddenDepthPass;
import com.teslicek.txoptimizations.PipelinePassStamp;
import com.teslicek.txoptimizations.PipelineUniforms;
import com.teslicek.txoptimizations.TextureUniformBinding;
import com.teslicek.txoptimizations.UniformIds;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.joml.Vector4fc;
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
    private List<RenderPassDescriptor.Attachment<Optional<Vector4fc>>> colorAttachments;

    @Shadow
    private boolean constantsPushed;

    @Shadow
    @Final
    private boolean hasDepthAttachment;

    @Shadow
    @Final
    private DeviceLimits deviceLimits;

    @Unique
    private static long txoptimizations$passes;

    @Unique
    private static final int VERTEX_BUFFER_SLOTS = 16;

    @Unique
    private IndexType txoptimizations$indexType;

    @Unique
    private long txoptimizations$pass;

    @Unique
    private long txoptimizations$uniformAlignmentMask;

    @Unique
    private Object[] txoptimizations$values;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void txoptimizations$numberPass(CallbackInfo ci) {
        int alignment = this.deviceLimits.minUniformOffsetAlignment();

        if (Integer.bitCount(alignment) != 1)
            throw new IllegalStateException("The device's minimum uniform buffer offset alignment " + alignment + " is not a power of two");

        if (FrontendGpuDevice.STRICT_VALIDATION)
            throw new IllegalStateException("Strict render pass validation reads the uniform map, which TxOptimizations replaces with uniform ids");

        txoptimizations$passes ++;
        this.txoptimizations$pass                 = txoptimizations$passes;
        this.txoptimizations$uniformAlignmentMask = alignment - 1L;
        this.txoptimizations$values               = new Object[UniformIds.count()];
    }

    @Overwrite
    public void setPipeline(CompiledRenderPipeline pipeline) {
        if (pipeline == this.boundPipeline)
            return;

        if (!(pipeline instanceof FrontendRenderPipeline frontendPipeline))
            throw new IllegalArgumentException("Pipeline must be instance of FrontendCompiledRenderPipeline");

        PipelinePassStamp stamp = (PipelinePassStamp) (Object) frontendPipeline;

        if (stamp.txoptimizations$getValidatedPass() != this.txoptimizations$pass) {
            stamp.txoptimizations$setValidatedPass(this.txoptimizations$pass);
            this.txoptimizations$validateColorTargets(frontendPipeline);

            if (frontendPipeline.wantsDepthTexture() && !this.hasDepthAttachment && ((HiddenDepthPass) this.backend).txoptimizations$hidesDepth())
                throw new IllegalStateException("Render pipeline " + frontendPipeline.name() + " tests depth in a pass without a depth attachment that continues a rendering with one");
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

        if (slot < 0 || slot >= VERTEX_BUFFER_SLOTS)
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

    @Unique
    private void txoptimizations$validateColorTargets(FrontendRenderPipeline pipeline) {
        List<ColorTargetState> colorTargetStates = pipeline.colorTargetStates();

        if (colorTargetStates.size() != this.colorAttachments.size())
            throw new IllegalStateException("Render pass color attachment count must match pipeline color target state count.");

        for (int i = 0; i < this.colorAttachments.size(); i ++) {
            RenderPassDescriptor.Attachment<Optional<Vector4fc>> attachment = this.colorAttachments.get(i);

            if (attachment == null)
                continue;

            ColorTargetState colorTargetState = colorTargetStates.get(i);

            if (colorTargetState == null || colorTargetState.format() != attachment.textureView().texture().getFormat())
                throw new IllegalStateException("Render pass color attachment " + i + " format doesn't match pipeline format.");
        }
    }
}
