package com.teslicek.txoptimizations.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDebug;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.backend.vulkan.checkpoints.CheckpointExtension;
import com.teslicek.txoptimizations.FrameSpin;
import com.teslicek.txoptimizations.HeldMainPass;
import com.teslicek.txoptimizations.gpu.GpuPassProfiler;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPassLayouts;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRSynchronization2;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkClearAttachment;
import org.lwjgl.vulkan.VkClearRect;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDependencyInfo;
import org.lwjgl.vulkan.VkMemoryBarrier2;
import org.lwjgl.vulkan.VkSubpassEndInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = VulkanCommandEncoder.class, priority = 999)
public abstract class VulkanCommandEncoderDeferralMixin implements HeldMainPass {

    @Unique
    private static final long PIXEL_STAGES = KHRSynchronization2.VK_PIPELINE_STAGE_2_FRAGMENT_SHADER_BIT_KHR | KHRSynchronization2.VK_PIPELINE_STAGE_2_EARLY_FRAGMENT_TESTS_BIT_KHR | KHRSynchronization2.VK_PIPELINE_STAGE_2_LATE_FRAGMENT_TESTS_BIT_KHR | KHRSynchronization2.VK_PIPELINE_STAGE_2_COLOR_ATTACHMENT_OUTPUT_BIT_KHR | KHRSynchronization2.VK_PIPELINE_STAGE_2_COMPUTE_SHADER_BIT_KHR | KHRSynchronization2.VK_PIPELINE_STAGE_2_ALL_TRANSFER_BIT_KHR;

    @Unique
    private static final int IMAGE_ENTRY = 5;

    @Unique
    private static final int NO_IMAGE_ENTRY = -1;

    @Unique
    private static final int INDEXED_IMAGES = 16;

    @Unique
    private static final int IMAGE_CHAIN = 64;

    @Shadow
    private VkCommandBuffer currentCommandBuffer;

    @Shadow
    private VulkanRenderPass currentRenderPass;

    @Shadow
    @Final
    private VulkanDevice device;

    @Shadow
    @Final
    private CheckpointExtension.CheckpointStorage checkpointStorage;

    @Unique
    private final LongArrayList txoptimizations$pendingRanges = new LongArrayList();

    @Unique
    private final LongArrayList txoptimizations$pendingImages = new LongArrayList();

    @Unique
    private final Long2IntOpenHashMap txoptimizations$lastPendingImage = txoptimizations$imageIndex();

    @Unique
    private final long[] txoptimizations$rangeScratch = new long[3];

    @Unique
    private final long[] txoptimizations$uploadImage = new long[4];

    @Unique
    private int txoptimizations$deferDepth;

    @Unique
    private GpuTexture txoptimizations$clearColorTexture;

    @Unique
    private Vector4fc txoptimizations$clearColor;

    @Unique
    private GpuTexture txoptimizations$clearDepthTexture;

    @Unique
    private double txoptimizations$clearDepth;

    @Unique
    private boolean txoptimizations$barrierPending;

    @Unique
    private long txoptimizations$uploadBuffer;

    @Unique
    private long txoptimizations$uploadStart;

    @Unique
    private long txoptimizations$uploadEnd;

    @Unique
    private long txoptimizations$readBuffer;

    @Unique
    private long txoptimizations$readStart;

    @Unique
    private long txoptimizations$readEnd;

    @Unique
    private VulkanRenderPass txoptimizations$suspendedPass;

    @Unique
    private RenderPassDescriptor txoptimizations$suspendedDescriptor;

    @Unique
    private RenderPassDescriptor txoptimizations$openDescriptor;

    @Shadow
    public abstract VkCommandBuffer allocateAndBeginTransientCommandBuffer();

    @Shadow
    public abstract void clearDepthTextureUnsynced(MemoryStack stack, GpuTexture depthTexture, double clearDepth);

    @Shadow
    private void clearColorTextureUnsynced(MemoryStack stack, GpuTexture colorTexture, Vector4fc clearColor) {
        throw new AssertionError();
    }

    @Shadow
    private void memoryBarrier(MemoryStack stack) {
        throw new AssertionError();
    }

    @Overwrite
    private VkCommandBuffer commandBuffer() {
        this.txoptimizations$endSuspendedPass();

        if (this.txoptimizations$deferDepth == 0) {
            this.txoptimizations$flushClears();
            this.txoptimizations$flushBarrier();
        }

        if (this.currentCommandBuffer != null)
            return this.currentCommandBuffer;

        if (this.currentRenderPass != null)
            throw new IllegalStateException("Cannot start command buffer while inside RenderPass");

        this.currentCommandBuffer = this.allocateAndBeginTransientCommandBuffer();

        return this.currentCommandBuffer;
    }

    @Inject(method = "endCommandBuffer", at = @At("HEAD"))
    private void txoptimizations$flushBeforeEnd(CallbackInfo ci) {
        this.txoptimizations$endSuspendedPass(FrameSpin.isFastFrames() && this.txoptimizations$suspendedPass != null && txoptimizations$drawsMainTarget(this.txoptimizations$suspendedDescriptor));
        this.txoptimizations$flushClears();
        this.txoptimizations$flushBarrier();
    }

    @Inject(method = "clearDepthTexture", at = @At("HEAD"), cancellable = true)
    private void txoptimizations$deferDepthClear(GpuTexture depthTexture, double clearDepth, CallbackInfo ci) {
        if (this.txoptimizations$clearColorTexture != null || this.txoptimizations$clearDepthTexture != null && this.txoptimizations$clearDepthTexture != depthTexture)
            this.txoptimizations$flushClears();

        this.txoptimizations$clearDepthTexture = depthTexture;
        this.txoptimizations$clearDepth        = clearDepth;
        ci.cancel();
    }

    @Inject(method = "clearColorAndDepthTextures(Lcom/mojang/renderpearl/api/textures/GpuTexture;Lorg/joml/Vector4fc;Lcom/mojang/renderpearl/api/textures/GpuTexture;D)V", at = @At("HEAD"), cancellable = true)
    private void txoptimizations$deferColorAndDepthClear(GpuTexture colorTexture, Vector4fc clearColor, GpuTexture depthTexture, double clearDepth, CallbackInfo ci) {
        this.txoptimizations$flushClears();
        this.txoptimizations$clearColorTexture = colorTexture;
        this.txoptimizations$clearColor        = clearColor;
        this.txoptimizations$clearDepthTexture = depthTexture;
        this.txoptimizations$clearDepth        = clearDepth;
        ci.cancel();
    }

    @Inject(method = "createRenderPass", at = @At("HEAD"), cancellable = true)
    private void txoptimizations$continueSuspendedPass(RenderPassDescriptor descriptor, CallbackInfoReturnable<RenderPassBackend> cir) {
        if (!this.txoptimizations$canContinue(descriptor))
            return;

        VkCommandBuffer      commandBuffer = this.currentCommandBuffer;
        Supplier<String>     previousLabel = this.txoptimizations$suspendedPass.getLabel();
        VulkanDebug          debug         = this.device.instance().debug();
        GpuTextureView       output        = descriptor.attachments().getFirst().textureView();
        RenderPassDescriptor instance      = this.txoptimizations$suspendedDescriptor;

        debug.endDebugGroup(commandBuffer);
        this.checkpointStorage.recordCheckpoint(commandBuffer, CheckpointExtension.CheckpointType.END_RENDER_PASS, previousLabel);
        debug.beginDebugGroup(commandBuffer, descriptor.label());
        this.checkpointStorage.recordCheckpoint(commandBuffer, CheckpointExtension.CheckpointType.BEGIN_RENDER_PASS, descriptor.label());

        this.txoptimizations$suspendedPass       = null;
        this.txoptimizations$suspendedDescriptor = null;
        this.txoptimizations$openDescriptor      = instance;
        this.currentRenderPass                   = new VulkanRenderPass(this.device, (VulkanCommandEncoder) (Object) this, commandBuffer, this.checkpointStorage, descriptor.renderArea(), output.getWidth(0), output.getHeight(0), descriptor.label());

        if (this.txoptimizations$clearDepthTexture != null)
            this.txoptimizations$clearDepthInPass(commandBuffer, descriptor.renderArea());

        cir.setReturnValue(this.currentRenderPass);
    }

    @Override
    public @Nullable GpuTextureView txoptimizations$heldDepthFor(GpuTextureView color) {
        RenderPassDescriptor held = this.txoptimizations$suspendedDescriptor;

        if (held == null || !held.layout().equals(RenderPassLayouts.COLOR_DEPTH) || held.attachments().getFirst().textureView() != color)
            return null;

        return held.attachments().get(held.layout().subpass(0).depthStencilAttachment()).textureView();
    }

    @Inject(method = "createRenderPass", at = @At("RETURN"))
    private void txoptimizations$rememberDescriptor(RenderPassDescriptor descriptor, CallbackInfoReturnable<RenderPassBackend> cir) {
        this.txoptimizations$openDescriptor = descriptor;
    }

    @Inject(method = "submitRenderPass", at = @At("HEAD"), cancellable = true)
    private void txoptimizations$suspendPass(CallbackInfo ci) {
        if (this.currentRenderPass == null || GpuPassProfiler.isRunning() || !txoptimizations$keepsAttachments(this.txoptimizations$openDescriptor))
            return;

        if (this.txoptimizations$suspendedPass != null)
            throw new IllegalStateException("A render pass is already suspended");

        this.txoptimizations$suspendedPass       = this.currentRenderPass;
        this.txoptimizations$suspendedDescriptor = this.txoptimizations$openDescriptor;
        this.currentRenderPass                   = null;
        ci.cancel();
    }

    @ModifyVariable(method = "createRenderPass", at = @At("HEAD"), argsOnly = true)
    private RenderPassDescriptor txoptimizations$clearOnLoad(RenderPassDescriptor descriptor) {
        if (this.txoptimizations$clearColorTexture == null && this.txoptimizations$clearDepthTexture == null || this.txoptimizations$canContinue(descriptor))
            return descriptor;

        RenderPass.RenderArea                 area        = descriptor.renderArea();
        RenderPassLayout                      layout      = descriptor.layout();
        List<RenderPassDescriptor.Attachment> attachments = new ArrayList<>(descriptor.attachments());

        for (int index = 0; index < attachments.size(); index ++) {
            RenderPassDescriptor.Attachment attachment = attachments.get(index);
            GpuTextureView                  view       = attachment.textureView();

            if (!attachment.load() && attachment.clearValue() == null || !txoptimizations$usesAttachment(layout, index))
                continue;

            if (this.txoptimizations$clearColorTexture != null && txoptimizations$coversTexture(view, this.txoptimizations$clearColorTexture, area)) {
                if (attachment.clearValue() == null)
                    attachments.set(index, new RenderPassDescriptor.Attachment(view, true, attachment.store(), new RenderPassDescriptor.Attachment.ClearValue(this.txoptimizations$clearColor, 0.0F, (byte) 0)));

                this.txoptimizations$clearColorTexture = null;
                continue;
            }

            if (this.txoptimizations$clearDepthTexture == null || !txoptimizations$coversTexture(view, this.txoptimizations$clearDepthTexture, area))
                continue;

            if (attachment.clearValue() == null && view.texture().getFormat().hasStencilAspect())
                continue;

            if (attachment.clearValue() == null)
                attachments.set(index, new RenderPassDescriptor.Attachment(view, true, attachment.store(), new RenderPassDescriptor.Attachment.ClearValue(new Vector4f(), (float) this.txoptimizations$clearDepth, (byte) 0)));

            this.txoptimizations$clearDepthTexture = null;
        }

        this.txoptimizations$flushClears();

        return new RenderPassDescriptor(descriptor.label(), layout, attachments, area);
    }

    @Inject(method = "writeToBuffer", at = @At("HEAD"))
    private void txoptimizations$beginUpload(GpuBufferSlice destination, ByteBuffer data, CallbackInfo ci) {
        long buffer = ((VulkanGpuBuffer) destination.buffer()).vkBuffer();
        long start  = destination.offset();
        long end    = start + data.remaining();

        if (this.txoptimizations$overlapsPending(buffer, start, end))
            this.txoptimizations$flushBarrier();

        this.txoptimizations$uploadBuffer = buffer;
        this.txoptimizations$uploadStart  = start;
        this.txoptimizations$uploadEnd    = end;
        this.txoptimizations$readBuffer   = 0L;
        this.txoptimizations$deferDepth ++;
    }

    @Inject(method = "copyToBuffer", at = @At("HEAD"))
    private void txoptimizations$beginCopy(GpuBufferSlice source, GpuBufferSlice target, CallbackInfo ci) {
        long sourceBuffer = ((VulkanGpuBuffer) source.buffer()).vkBuffer();
        long targetBuffer = ((VulkanGpuBuffer) target.buffer()).vkBuffer();
        long sourceStart  = source.offset();
        long sourceEnd    = sourceStart + source.length();
        long targetStart  = target.offset();
        long targetEnd    = targetStart + source.length();

        if (this.txoptimizations$overlapsPending(sourceBuffer, sourceStart, sourceEnd) || this.txoptimizations$overlapsPending(targetBuffer, targetStart, targetEnd))
            this.txoptimizations$flushBarrier();

        this.txoptimizations$uploadBuffer = targetBuffer;
        this.txoptimizations$uploadStart  = targetStart;
        this.txoptimizations$uploadEnd    = targetEnd;
        this.txoptimizations$readBuffer   = sourceBuffer;
        this.txoptimizations$readStart    = sourceStart;
        this.txoptimizations$readEnd      = sourceEnd;
        this.txoptimizations$deferDepth ++;
    }

    @Inject(method = "writeToTexture", at = @At("HEAD"))
    private void txoptimizations$beginTextureWrite(GpuTexture destination, ByteBuffer source, int mipLevel, int depthOrLayer, int destX, int destY, int width, int height, CallbackInfo ci) {
        this.txoptimizations$beginTextureUpload(destination, mipLevel, depthOrLayer, destX, destY, width, height, 0L, 0L, 0L);
    }

    @Inject(method = "copyBufferToTexture", at = @At("HEAD"))
    private void txoptimizations$beginTextureCopy(GpuBufferSlice source, int sourceX, int sourceY, int sourceWidth, int sourceHeight, GpuTexture destination, int destinationX, int destinationY, int copyWidth, int copyHeight, int mipLevel, int arrayLayer, CallbackInfo ci) {
        if (sourceWidth < sourceX + copyWidth)
            throw new IllegalStateException("Buffer to texture copy reads rows of " + sourceWidth + " texels but copies " + copyWidth + " from texel " + sourceX);

        long texelSize = destination.getFormat().blockSize();
        long start     = source.offset() + (sourceX + (long) sourceY * sourceWidth) * texelSize;
        long end       = start + ((long) (copyHeight - 1) * sourceWidth + copyWidth) * texelSize;

        this.txoptimizations$beginTextureUpload(destination, mipLevel, arrayLayer, destinationX, destinationY, copyWidth, copyHeight, ((VulkanGpuBuffer) source.buffer()).vkBuffer(), start, end);
    }

    @Inject(method = "writeTimestamp", at = @At("HEAD"))
    private void txoptimizations$beginTimestamp(CallbackInfo ci) {
        this.txoptimizations$deferDepth ++;
    }

    @Inject(method = {"writeTimestamp", "writeToBuffer", "copyToBuffer", "writeToTexture", "copyBufferToTexture"}, at = @At("RETURN"))
    private void txoptimizations$endDeferred(CallbackInfo ci) {
        this.txoptimizations$deferDepth --;
    }

    @Redirect(method = {"writeToBuffer", "copyToBuffer", "writeToTexture", "copyBufferToTexture"}, at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanCommandEncoder;memoryBarrier(Lorg/lwjgl/system/MemoryStack;)V"))
    private void txoptimizations$deferUploadBarrier(VulkanCommandEncoder encoder, MemoryStack stack) {
        if (this.txoptimizations$uploadBuffer != 0L)
            this.txoptimizations$addPending(this.txoptimizations$uploadBuffer, this.txoptimizations$uploadStart, this.txoptimizations$uploadEnd);
        else
            this.txoptimizations$addPendingImage();

        if (this.txoptimizations$readBuffer != 0L)
            this.txoptimizations$addPending(this.txoptimizations$readBuffer, this.txoptimizations$readStart, this.txoptimizations$readEnd);

        this.txoptimizations$barrierPending = true;
    }

    @Unique
    private void txoptimizations$beginTextureUpload(GpuTexture destination, int mipLevel, int layer, int x, int y, int width, int height, long readBuffer, long readStart, long readEnd) {
        if (this.currentRenderPass != null)
            throw new IllegalStateException("Texture upload to " + destination.getLabel() + " recorded inside render pass " + this.currentRenderPass.getLabel().get());

        if (mipLevel < 0 || layer < 0 || x < 0 || y < 0 || width <= 0 || height <= 0)
            throw new IllegalStateException("Texture upload to mip " + mipLevel + " layer " + layer + " at " + x + "," + y + " sized " + width + "x" + height + " is invalid");

        if (destination == this.txoptimizations$clearColorTexture || destination == this.txoptimizations$clearDepthTexture)
            this.txoptimizations$flushClears();

        long[] rect = this.txoptimizations$uploadImage;

        rect[0] = ((VulkanGpuTexture) destination).vkImage();
        rect[1] = (long) mipLevel << 32 | layer;
        rect[2] = (long) x << 32 | x + width;
        rect[3] = (long) y << 32 | y + height;

        if (this.txoptimizations$needsImageBarrier(rect) || readBuffer != 0L && this.txoptimizations$overlapsPending(readBuffer, readStart, readEnd))
            this.txoptimizations$flushBarrier();

        this.txoptimizations$uploadBuffer = 0L;
        this.txoptimizations$readBuffer   = readBuffer;
        this.txoptimizations$readStart    = readStart;
        this.txoptimizations$readEnd      = readEnd;
        this.txoptimizations$deferDepth ++;
    }

    @Unique
    private boolean txoptimizations$needsImageBarrier(long[] rect) {
        LongArrayList images = this.txoptimizations$pendingImages;
        int           walked = 0;

        for (int entry = this.txoptimizations$lastPendingImage.get(rect[0]); entry != NO_IMAGE_ENTRY; entry = (int) images.getLong(entry * IMAGE_ENTRY + 4)) {
            int at = entry * IMAGE_ENTRY;

            if (images.getLong(at + 1) == rect[1] && txoptimizations$overlaps(images.getLong(at + 2), rect[2]) && txoptimizations$overlaps(images.getLong(at + 3), rect[3]))
                return true;

            walked ++;

            if (walked == IMAGE_CHAIN)
                return true;
        }

        return false;
    }

    @Unique
    private void txoptimizations$addPendingImage() {
        LongArrayList images = this.txoptimizations$pendingImages;
        long[]        rect   = this.txoptimizations$uploadImage;
        int           entry  = images.size() / IMAGE_ENTRY;

        images.addElements(images.size(), rect, 0, 4);
        images.add(this.txoptimizations$lastPendingImage.put(rect[0], entry));
    }

    @Unique
    private boolean txoptimizations$canContinue(RenderPassDescriptor descriptor) {
        RenderPassDescriptor previous = this.txoptimizations$suspendedDescriptor;

        if (this.txoptimizations$suspendedPass == null || GpuPassProfiler.isRunning() || this.txoptimizations$barrierPending || this.txoptimizations$clearColorTexture != null)
            return false;

        if (!txoptimizations$keepsAttachments(descriptor) || !descriptor.layout().equals(previous.layout()) || !descriptor.renderArea().equals(previous.renderArea()))
            return false;

        List<RenderPassDescriptor.Attachment> attachments         = descriptor.attachments();
        List<RenderPassDescriptor.Attachment> previousAttachments = previous.attachments();

        for (int index = 0; index < attachments.size(); index ++) {
            RenderPassDescriptor.Attachment attachment = attachments.get(index);

            if (attachment.textureView() != previousAttachments.get(index).textureView() || !attachment.load() || attachment.clearValue() != null)
                return false;
        }

        if (this.txoptimizations$clearDepthTexture == null)
            return true;

        int depth = descriptor.layout().subpass(0).depthStencilAttachment();

        return depth != RenderPassLayout.ATTACHMENT_UNUSED && txoptimizations$coversTexture(attachments.get(depth).textureView(), this.txoptimizations$clearDepthTexture, descriptor.renderArea());
    }

    @Unique
    private void txoptimizations$clearDepthInPass(VkCommandBuffer commandBuffer, RenderPass.RenderArea area) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkClearAttachment.Buffer attachment = VkClearAttachment.calloc(1, stack);
            VkClearRect.Buffer       rect       = VkClearRect.calloc(1, stack);

            attachment.get(0).aspectMask(VK10.VK_IMAGE_ASPECT_DEPTH_BIT);
            attachment.get(0).clearValue().depthStencil().depth((float) this.txoptimizations$clearDepth);
            rect.get(0).rect().offset().set(area.x(), area.y());
            rect.get(0).rect().extent().set(area.width(), area.height());
            rect.get(0).baseArrayLayer(0);
            rect.get(0).layerCount(1);
            VK10.vkCmdClearAttachments(commandBuffer, attachment, rect);
        }

        this.txoptimizations$clearDepthTexture = null;
    }

    @Unique
    private void txoptimizations$endSuspendedPass() {
        this.txoptimizations$endSuspendedPass(false);
    }

    @Unique
    private void txoptimizations$endSuspendedPass(boolean pixelsOnly) {
        VulkanRenderPass pass = this.txoptimizations$suspendedPass;

        if (pass == null)
            return;

        VkCommandBuffer commandBuffer = this.currentCommandBuffer;

        this.txoptimizations$suspendedPass       = null;
        this.txoptimizations$suspendedDescriptor = null;

        try (MemoryStack stack = MemoryStack.stackPush()) {
            VK12.vkCmdEndRenderPass2(commandBuffer, VkSubpassEndInfo.calloc(stack).sType$Default());
        }

        this.device.instance().debug().endDebugGroup(commandBuffer);
        this.checkpointStorage.recordCheckpoint(commandBuffer, CheckpointExtension.CheckpointType.END_RENDER_PASS, pass.getLabel());

        try (MemoryStack stack = MemoryStack.stackPush()) {
            if (pixelsOnly)
                txoptimizations$pixelBarrier(commandBuffer, stack);
            else
                VulkanCommandEncoder.memoryBarrier(commandBuffer, stack);
        }
    }

    @Unique
    private static void txoptimizations$pixelBarrier(VkCommandBuffer commandBuffer, MemoryStack stack) {
        VkMemoryBarrier2.Buffer barrier = VkMemoryBarrier2.calloc(1, stack).sType$Default();

        barrier.srcStageMask(KHRSynchronization2.VK_PIPELINE_STAGE_2_ALL_COMMANDS_BIT_KHR);
        barrier.srcAccessMask(KHRSynchronization2.VK_ACCESS_2_MEMORY_READ_BIT_KHR | KHRSynchronization2.VK_ACCESS_2_MEMORY_WRITE_BIT_KHR);
        barrier.dstStageMask(PIXEL_STAGES);
        barrier.dstAccessMask(KHRSynchronization2.VK_ACCESS_2_MEMORY_READ_BIT_KHR | KHRSynchronization2.VK_ACCESS_2_MEMORY_WRITE_BIT_KHR);
        KHRSynchronization2.vkCmdPipelineBarrier2KHR(commandBuffer, VkDependencyInfo.calloc(stack).sType$Default().pMemoryBarriers(barrier));
    }

    @Unique
    private static boolean txoptimizations$drawsMainTarget(RenderPassDescriptor descriptor) {
        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();

        for (RenderPassDescriptor.Attachment attachment : descriptor.attachments()) {
            GpuTexture texture = attachment.textureView().texture();

            if (texture != target.getColorTexture() && texture != target.getDepthTexture())
                return false;
        }

        return true;
    }

    @Unique
    private void txoptimizations$flushClears() {
        this.txoptimizations$endSuspendedPass();

        GpuTexture color = this.txoptimizations$clearColorTexture;
        GpuTexture depth = this.txoptimizations$clearDepthTexture;

        if (color == null && depth == null)
            return;

        this.txoptimizations$clearColorTexture = null;
        this.txoptimizations$clearDepthTexture = null;

        try (MemoryStack stack = MemoryStack.stackPush()) {
            if (color != null)
                this.clearColorTextureUnsynced(stack, color, this.txoptimizations$clearColor);

            if (depth != null)
                this.clearDepthTextureUnsynced(stack, depth, this.txoptimizations$clearDepth);

            this.memoryBarrier(stack);
        }
    }

    @Unique
    private void txoptimizations$flushBarrier() {
        this.txoptimizations$endSuspendedPass();

        if (!this.txoptimizations$barrierPending)
            return;

        if (this.currentCommandBuffer == null)
            throw new IllegalStateException("Upload barrier pending without a recording command buffer");

        this.txoptimizations$barrierPending = false;
        this.txoptimizations$pendingRanges.clear();
        this.txoptimizations$pendingImages.clear();
        this.txoptimizations$lastPendingImage.clear();
        this.txoptimizations$lastPendingImage.trim(INDEXED_IMAGES);

        try (MemoryStack stack = MemoryStack.stackPush()) {
            VulkanCommandEncoder.memoryBarrier(this.currentCommandBuffer, stack);
        }
    }

    @Unique
    private boolean txoptimizations$overlapsPending(long buffer, long start, long end) {
        LongArrayList ranges = this.txoptimizations$pendingRanges;
        int           before = this.txoptimizations$firstPendingAtOrAfter(buffer, end) - 1;

        return before >= 0 && ranges.getLong(before * 3) == buffer && start < ranges.getLong(before * 3 + 2);
    }

    @Unique
    private void txoptimizations$addPending(long buffer, long start, long end) {
        LongArrayList ranges = this.txoptimizations$pendingRanges;
        int           first  = this.txoptimizations$firstPendingAtOrAfter(buffer, start);
        int           count  = ranges.size() / 3;
        long          from   = start;
        long          to     = end;

        if (first > 0 && ranges.getLong((first - 1) * 3) == buffer && ranges.getLong((first - 1) * 3 + 2) >= start) {
            first --;
            from = ranges.getLong(first * 3 + 1);
            to   = Math.max(to, ranges.getLong(first * 3 + 2));
        }

        int last = first;

        while (last < count && ranges.getLong(last * 3) == buffer && ranges.getLong(last * 3 + 1) <= to) {
            to = Math.max(to, ranges.getLong(last * 3 + 2));
            last ++;
        }

        long[] range = this.txoptimizations$rangeScratch;

        range[0] = buffer;
        range[1] = from;
        range[2] = to;

        ranges.removeElements(first * 3, last * 3);
        ranges.addElements(first * 3, range, 0, 3);
    }

    @Unique
    private int txoptimizations$firstPendingAtOrAfter(long buffer, long start) {
        LongArrayList ranges = this.txoptimizations$pendingRanges;
        int           low    = 0;
        int           high   = ranges.size() / 3;

        while (low < high) {
            int  middle       = low + high >>> 1;
            long middleBuffer = ranges.getLong(middle * 3);

            if (middleBuffer < buffer || middleBuffer == buffer && ranges.getLong(middle * 3 + 1) < start)
                low = middle + 1;
            else
                high = middle;
        }

        return low;
    }

    @Unique
    private static boolean txoptimizations$keepsAttachments(RenderPassDescriptor descriptor) {
        RenderPassLayout layout = descriptor.layout();

        if (layout.subpasses().size() != 1 || !layout.subpass(0).inputAttachments().isEmpty())
            return false;

        for (RenderPassDescriptor.Attachment attachment : descriptor.attachments()) {
            if (!attachment.store())
                return false;
        }

        return true;
    }

    @Unique
    private static boolean txoptimizations$usesAttachment(RenderPassLayout layout, int attachment) {
        for (RenderPassLayout.Subpass subpass : layout.subpasses()) {
            if (subpass.depthStencilAttachment() == attachment || subpass.colorAttachments().contains((byte) attachment) || subpass.inputAttachments().contains((byte) attachment))
                return true;
        }

        return false;
    }

    @Unique
    private static Long2IntOpenHashMap txoptimizations$imageIndex() {
        Long2IntOpenHashMap index = new Long2IntOpenHashMap(INDEXED_IMAGES);

        index.defaultReturnValue(NO_IMAGE_ENTRY);

        return index;
    }

    @Unique
    private static boolean txoptimizations$overlaps(long span, long other) {
        return (int) (span >>> 32) < (int) other && (int) (other >>> 32) < (int) span;
    }

    @Unique
    private static boolean txoptimizations$coversTexture(GpuTextureView view, GpuTexture texture, RenderPass.RenderArea area) {
        return view.texture() == texture && view.baseMipLevel() == 0 && view.mipLevels() == texture.getMipLevels() && area.fillsTexture(view);
    }
}
