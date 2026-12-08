package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.device.GpuSurface;
import com.mojang.renderpearl.api.device.SurfaceException;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.api.CommandEncoderBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuSurface;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import com.mojang.renderpearl.backend.vulkan.VulkanQueue;
import com.mojang.renderpearl.backend.vulkan.VulkanUtils;
import com.teslicek.txoptimizations.FramePath;
import com.teslicek.txoptimizations.FrontSubmission;
import com.teslicek.txoptimizations.PresentThread;
import com.teslicek.txoptimizations.ScreenCopyDraw;
import com.teslicek.txoptimizations.gpu.GpuPassProfiler;
import it.unimi.dsi.fastutil.longs.LongList;
import java.nio.LongBuffer;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRSwapchain;
import org.lwjgl.vulkan.KHRSynchronization2;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkCommandBufferAllocateInfo;
import org.lwjgl.vulkan.VkCommandBufferBeginInfo;
import org.lwjgl.vulkan.VkCommandPoolCreateInfo;
import org.lwjgl.vulkan.VkDependencyInfo;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkImageBlit;
import org.lwjgl.vulkan.VkImageMemoryBarrier2;
import org.lwjgl.vulkan.VkImageSubresourceLayers;
import org.lwjgl.vulkan.VkImageSubresourceRange;
import org.lwjgl.vulkan.VkMemoryBarrier2;
import org.lwjgl.vulkan.VkOffset3D;
import org.lwjgl.vulkan.VkPresentInfoKHR;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkSurfaceCapabilitiesKHR;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VulkanGpuSurface.class)
public abstract class VulkanGpuSurfaceMixin {

    @Unique
    private static final int RESET_COMMAND_BUFFER = 2;

    @Unique
    private static final int SIMULTANEOUS_USE = 4;

    @Unique
    private static final long TRANSFER_STAGE = 4096L;

    @Unique
    private static final long TRANSFER_WRITE = 4096L;

    @Unique
    private static final long TRANSFER_READ = 2048L;

    @Unique
    private static final long ALL_COMMANDS = 65536L;

    @Unique
    private static final long BLIT_STAGE = 0x400000000L;

    @Unique
    private static final long NO_STAGE = 0L;

    @Unique
    private static final long COLOR_OUTPUT_STAGE = 1024L;

    @Unique
    private static final long COLOR_WRITE = 256L;

    @Unique
    private static final long FRAGMENT_SHADER_STAGE = 128L;

    @Unique
    private static final int COLOR_ATTACHMENT_USAGE = 16;

    @Unique
    private static final int LAYOUT_COLOR_ATTACHMENT = 2;

    @Unique
    private static final int LAYOUT_UNDEFINED = 0;

    @Unique
    private static final int LAYOUT_GENERAL = 1;

    @Unique
    private static final int LAYOUT_TRANSFER_DESTINATION = 7;

    @Unique
    private static final int LAYOUT_PRESENT = 1000001002;

    @Unique
    private static final int COLOR_ASPECT = 1;

    @Unique
    private static final int NEAREST_FILTER = 0;

    @Shadow
    @Final
    private VulkanDevice device;

    @Shadow
    @Final
    private int swapchainImageFormat;

    @Shadow
    private long swapchain;

    @Shadow
    private int swapchainWidth;

    @Shadow
    private int swapchainHeight;

    @Shadow
    @Final
    private LongList swapchainImages;

    @Shadow
    @Final
    private long[] acquireSemaphores;

    @Shadow
    private int currentAcquireSemaphore;

    @Shadow
    private long[] presentSemaphores;

    @Shadow
    private int currentImageIndex;

    @Shadow
    private boolean swapchainOutOfDate;

    @Unique
    private long txoptimizations$blitPool;

    @Unique
    private VkCommandBuffer[] txoptimizations$blits = new VkCommandBuffer[0];

    @Unique
    private long[] txoptimizations$blitSwapchains = new long[0];

    @Unique
    private long[] txoptimizations$blitSources = new long[0];

    @Unique
    private Object[] txoptimizations$blitTextures = new Object[0];

    @Unique
    private int[] txoptimizations$blitMips = new int[0];

    @Unique
    private int[] txoptimizations$blitWidths = new int[0];

    @Unique
    private int[] txoptimizations$blitHeights = new int[0];

    @Unique
    private long[] txoptimizations$blitViews = new long[0];

    @Unique
    private long[] txoptimizations$targetViews = new long[0];

    @Unique
    private @Nullable ScreenCopyDraw txoptimizations$copyDraw;

    @Inject(method = "blitFromTexture", at = @At("HEAD"), cancellable = true)
    private void txoptimizations$reuseBlit(CommandEncoderBackend commandEncoder, GpuTextureView textureView, CallbackInfo ci) {
        if (GpuPassProfiler.isRunning() || this.swapchainOutOfDate)
            return;

        int index = this.currentImageIndex;

        if (index == -1)
            throw new IllegalStateException("No swapchain image is acquired for the screen copy");

        VulkanGpuTexture texture = (VulkanGpuTexture) textureView.texture();
        long             source  = texture.vkImage();
        int  mip    = textureView.baseMipLevel();
        int  width  = Math.min(this.swapchainWidth, textureView.getWidth(0));
        int  height = Math.min(this.swapchainHeight, textureView.getHeight(0));

        boolean              worker  = FramePath.frameUsesWorker();
        int                  slot    = worker && ScreenCopyDraw.supports(this.swapchainImageFormat) ? index : index + this.swapchainImages.size();
        long                 view    = ((VulkanGpuTextureView) textureView).vkImageView();
        VulkanCommandEncoder encoder = (VulkanCommandEncoder) commandEncoder;
        VkCommandBuffer      blit    = this.txoptimizations$blit(slot, texture, source, view, mip, width, height);

        if (worker)
            ((FrontSubmission) ((VulkanCommandEncoderSubmissionAccessor) encoder).txoptimizations$submissionBuilder()).txoptimizations$waitInBatch(this.acquireSemaphores[this.currentAcquireSemaphore], 0L, BLIT_STAGE);
        else
            encoder.waitSemaphore(this.acquireSemaphores[this.currentAcquireSemaphore], 0L, ALL_COMMANDS);
        encoder.execute(blit);
        encoder.signalSemaphore(this.presentSemaphores[index], 0L, ALL_COMMANDS);
        ci.cancel();
    }

    @Inject(method = {"configure", "close"}, at = @At("HEAD"))
    private void txoptimizations$forgetBlits(CallbackInfo ci) {
        if (this.txoptimizations$blitPool == 0L)
            return;

        PresentThread.drain();

        VkDevice vkDevice = this.device.vkDevice();

        VulkanUtils.crashIfFailure(this.device, VK12.vkDeviceWaitIdle(vkDevice), "Failed to wait for the device before dropping screen copies");
        VK12.vkDestroyCommandPool(vkDevice, this.txoptimizations$blitPool, null);

        for (long view : this.txoptimizations$targetViews) {
            if (view != 0L)
                Objects.requireNonNull(this.txoptimizations$copyDraw, "A swapchain view was made without the screen copy draw").destroyView(view);
        }

        this.txoptimizations$blitPool     = 0L;
        this.txoptimizations$blits        = new VkCommandBuffer[0];
        this.txoptimizations$blitTextures = new Object[0];
        this.txoptimizations$blitViews    = new long[0];
        this.txoptimizations$targetViews  = new long[0];
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void txoptimizations$closeCopyDraw(CallbackInfo ci) {
        if (this.txoptimizations$copyDraw == null)
            return;

        VulkanUtils.crashIfFailure(this.device, VK12.vkDeviceWaitIdle(this.device.vkDevice()), "Failed to wait for the device before dropping the screen copy draw");
        this.txoptimizations$copyDraw.close();
        this.txoptimizations$copyDraw = null;
    }

    @ModifyArg(method = "configure", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkSwapchainCreateInfoKHR;imageUsage(I)Lorg/lwjgl/vulkan/VkSwapchainCreateInfoKHR;"))
    private int txoptimizations$drawableSwapchain(int usage) {
        if (!ScreenCopyDraw.supports(this.swapchainImageFormat))
            return usage;

        return usage | COLOR_ATTACHMENT_USAGE;
    }

    @Unique
    private VkCommandBuffer txoptimizations$blit(int index, VulkanGpuTexture texture, long source, long view, int mip, int width, int height) {
        if (this.txoptimizations$blits.length != this.swapchainImages.size() * 2)
            this.txoptimizations$allocateBlits();

        VkCommandBuffer blit = this.txoptimizations$blits[index];

        if (this.txoptimizations$blitSwapchains[index] == this.swapchain && this.txoptimizations$blitTextures[index] == texture && this.txoptimizations$blitSources[index] == source && this.txoptimizations$blitMips[index] == mip && this.txoptimizations$blitWidths[index] == width && this.txoptimizations$blitHeights[index] == height && this.txoptimizations$blitViews[index] == view)
            return blit;

        if (this.txoptimizations$blitSwapchains[index] != 0L)
            VulkanUtils.crashIfFailure(this.device, VK12.vkDeviceWaitIdle(this.device.vkDevice()), "Failed to wait for the device before recording a screen copy");

        if (this.txoptimizations$copyDraw == null && index < this.swapchainImages.size())
            this.txoptimizations$copyDraw = new ScreenCopyDraw(this.device, this.swapchainImageFormat);

        this.txoptimizations$record(blit, index, source, view, mip, width, height);
        this.txoptimizations$blitSwapchains[index] = this.swapchain;
        this.txoptimizations$blitTextures[index]   = texture;
        this.txoptimizations$blitSources[index]    = source;
        this.txoptimizations$blitMips[index]       = mip;
        this.txoptimizations$blitWidths[index]     = width;
        this.txoptimizations$blitHeights[index]    = height;
        this.txoptimizations$blitViews[index]      = view;

        return blit;
    }

    @Unique
    private void txoptimizations$allocateBlits() {
        VkDevice vkDevice = this.device.vkDevice();
        int      count    = this.swapchainImages.size() * 2;

        if (this.txoptimizations$blitPool != 0L)
            throw new IllegalStateException("Screen copies were allocated in " + this.txoptimizations$blits.length + " slots but the swapchain needs " + count);

        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkCommandPoolCreateInfo poolInfo = VkCommandPoolCreateInfo.calloc(stack).sType$Default();

            poolInfo.flags(RESET_COMMAND_BUFFER);
            poolInfo.queueFamilyIndex(this.device.graphicsQueue().queueFamilyIndex());

            LongBuffer pool = stack.mallocLong(1);

            VulkanUtils.crashIfFailure(this.device, VK12.vkCreateCommandPool(vkDevice, poolInfo, null, pool), "Failed to create the screen copy command pool");
            this.txoptimizations$blitPool = pool.get(0);

            VkCommandBufferAllocateInfo allocateInfo = VkCommandBufferAllocateInfo.calloc(stack).sType$Default();

            allocateInfo.commandPool(this.txoptimizations$blitPool);
            allocateInfo.level(VK12.VK_COMMAND_BUFFER_LEVEL_PRIMARY);
            allocateInfo.commandBufferCount(count);

            PointerBuffer handles = stack.mallocPointer(count);

            VulkanUtils.crashIfFailure(this.device, VK12.vkAllocateCommandBuffers(vkDevice, allocateInfo, handles), "Failed to allocate the screen copy command buffers");

            VkCommandBuffer[] blits = new VkCommandBuffer[count];

            for (int image = 0; image < count; image ++)
                blits[image] = new VkCommandBuffer(handles.get(image), vkDevice);

            this.txoptimizations$blits          = blits;
            this.txoptimizations$blitSwapchains = new long[count];
            this.txoptimizations$blitTextures   = new Object[count];
            this.txoptimizations$blitSources    = new long[count];
            this.txoptimizations$blitMips       = new int[count];
            this.txoptimizations$blitWidths     = new int[count];
            this.txoptimizations$blitHeights    = new int[count];
            this.txoptimizations$blitViews      = new long[count];
            this.txoptimizations$targetViews    = new long[this.swapchainImages.size()];
        }
    }

    @Unique
    private void txoptimizations$record(VkCommandBuffer blit, int index, long source, long view, int mip, int width, int height) {
        long swapchainImage = this.swapchainImages.getLong(index % this.swapchainImages.size());

        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkCommandBufferBeginInfo beginInfo = VkCommandBufferBeginInfo.calloc(stack).sType$Default();

            beginInfo.flags(SIMULTANEOUS_USE);
            VulkanUtils.crashIfFailure(this.device, VK12.vkResetCommandBuffer(blit, 0), "Failed to reset the screen copy command buffer");
            VulkanUtils.crashIfFailure(this.device, VK12.vkBeginCommandBuffer(blit, beginInfo), "Failed to begin the screen copy command buffer");

            if (index < this.swapchainImages.size())
                this.txoptimizations$recordDraw(blit, stack, Objects.requireNonNull(this.txoptimizations$copyDraw, "The screen copy draw was not created for a draw slot"), index, swapchainImage, view, width, height);
            else
                this.txoptimizations$recordBlit(blit, stack, swapchainImage, source, mip, width, height);

            VulkanUtils.crashIfFailure(this.device, VK12.vkEndCommandBuffer(blit), "Failed to end the screen copy command buffer");
        }
    }

    @Unique
    private void txoptimizations$recordDraw(VkCommandBuffer blit, MemoryStack stack, ScreenCopyDraw copyDraw, int index, long swapchainImage, long view, int width, int height) {
        long target = this.txoptimizations$targetViews[index];

        if (target == 0L) {
            target                                  = copyDraw.targetView(swapchainImage, this.swapchainImageFormat);
            this.txoptimizations$targetViews[index] = target;
        }

        VkImageMemoryBarrier2.Buffer toColor = VkImageMemoryBarrier2.calloc(1, stack).sType$Default();

        toColor.srcStageMask(BLIT_STAGE);
        toColor.srcAccessMask(0L);
        toColor.dstStageMask(COLOR_OUTPUT_STAGE);
        toColor.dstAccessMask(COLOR_WRITE);
        toColor.oldLayout(LAYOUT_UNDEFINED);
        toColor.newLayout(LAYOUT_COLOR_ATTACHMENT);
        toColor.srcQueueFamilyIndex(-1);
        toColor.dstQueueFamilyIndex(-1);
        toColor.image(swapchainImage);
        txoptimizations$colorRange(toColor.subresourceRange());
        KHRSynchronization2.vkCmdPipelineBarrier2KHR(blit, VkDependencyInfo.calloc(stack).sType$Default().pImageMemoryBarriers(toColor));
        copyDraw.record(blit, stack, target, view, width, height);

        VkImageMemoryBarrier2.Buffer toPresent = VkImageMemoryBarrier2.calloc(1, stack).sType$Default();

        toPresent.srcStageMask(COLOR_OUTPUT_STAGE);
        toPresent.srcAccessMask(COLOR_WRITE);
        toPresent.dstStageMask(NO_STAGE);
        toPresent.dstAccessMask(0L);
        toPresent.oldLayout(LAYOUT_COLOR_ATTACHMENT);
        toPresent.newLayout(LAYOUT_PRESENT);
        toPresent.srcQueueFamilyIndex(-1);
        toPresent.dstQueueFamilyIndex(-1);
        toPresent.image(swapchainImage);
        txoptimizations$colorRange(toPresent.subresourceRange());

        VkMemoryBarrier2.Buffer memory = VkMemoryBarrier2.calloc(1, stack).sType$Default();

        memory.srcStageMask(FRAGMENT_SHADER_STAGE);
        memory.srcAccessMask(0L);
        memory.dstStageMask(COLOR_OUTPUT_STAGE | TRANSFER_STAGE);
        memory.dstAccessMask(COLOR_WRITE | TRANSFER_WRITE);
        KHRSynchronization2.vkCmdPipelineBarrier2KHR(blit, VkDependencyInfo.calloc(stack).sType$Default().pMemoryBarriers(memory).pImageMemoryBarriers(toPresent));
    }

    @Unique
    private void txoptimizations$recordBlit(VkCommandBuffer blit, MemoryStack stack, long swapchainImage, long source, int mip, int width, int height) {
        VkImageMemoryBarrier2.Buffer toTransfer = VkImageMemoryBarrier2.calloc(1, stack).sType$Default();

        toTransfer.srcStageMask(BLIT_STAGE);
        toTransfer.srcAccessMask(0L);
        toTransfer.dstStageMask(TRANSFER_STAGE);
        toTransfer.dstAccessMask(TRANSFER_WRITE);
        toTransfer.oldLayout(LAYOUT_UNDEFINED);
        toTransfer.newLayout(LAYOUT_TRANSFER_DESTINATION);
        toTransfer.srcQueueFamilyIndex(-1);
        toTransfer.dstQueueFamilyIndex(-1);
        toTransfer.image(swapchainImage);
        txoptimizations$colorRange(toTransfer.subresourceRange());
        KHRSynchronization2.vkCmdPipelineBarrier2KHR(blit, VkDependencyInfo.calloc(stack).sType$Default().pImageMemoryBarriers(toTransfer));

        VkOffset3D.Buffer sourceOffsets      = VkOffset3D.calloc(2, stack);
        VkOffset3D.Buffer destinationOffsets = VkOffset3D.calloc(2, stack);

        sourceOffsets.get(0).set(0, 0, 0);
        sourceOffsets.get(1).set(width, height, 1);
        destinationOffsets.get(0).set(0, height, 0);
        destinationOffsets.get(1).set(width, 0, 1);

        VkImageBlit.Buffer region = VkImageBlit.calloc(1, stack);

        region.srcSubresource(txoptimizations$colorLayers(VkImageSubresourceLayers.calloc(stack), mip));
        region.srcOffsets(sourceOffsets);
        region.dstSubresource(txoptimizations$colorLayers(VkImageSubresourceLayers.calloc(stack), 0));
        region.dstOffsets(destinationOffsets);
        VK12.vkCmdBlitImage(blit, source, LAYOUT_GENERAL, swapchainImage, LAYOUT_TRANSFER_DESTINATION, region, NEAREST_FILTER);

        VkImageMemoryBarrier2.Buffer toPresent = VkImageMemoryBarrier2.calloc(1, stack).sType$Default();

        toPresent.srcStageMask(TRANSFER_STAGE);
        toPresent.srcAccessMask(TRANSFER_WRITE);
        toPresent.dstStageMask(NO_STAGE);
        toPresent.dstAccessMask(0L);
        toPresent.oldLayout(LAYOUT_TRANSFER_DESTINATION);
        toPresent.newLayout(LAYOUT_PRESENT);
        toPresent.srcQueueFamilyIndex(-1);
        toPresent.dstQueueFamilyIndex(-1);
        toPresent.image(swapchainImage);
        txoptimizations$colorRange(toPresent.subresourceRange());

        VkMemoryBarrier2.Buffer memory = VkMemoryBarrier2.calloc(1, stack).sType$Default();

        memory.srcStageMask(TRANSFER_STAGE);
        memory.srcAccessMask(TRANSFER_READ);
        memory.dstStageMask(COLOR_OUTPUT_STAGE | TRANSFER_STAGE);
        memory.dstAccessMask(COLOR_WRITE | TRANSFER_WRITE);
        KHRSynchronization2.vkCmdPipelineBarrier2KHR(blit, VkDependencyInfo.calloc(stack).sType$Default().pMemoryBarriers(memory).pImageMemoryBarriers(toPresent));
    }

    @Unique
    private static void txoptimizations$colorRange(VkImageSubresourceRange range) {
        range.aspectMask(COLOR_ASPECT);
        range.baseMipLevel(0);
        range.levelCount(1);
        range.baseArrayLayer(0);
        range.layerCount(1);
    }

    @Unique
    private static VkImageSubresourceLayers txoptimizations$colorLayers(VkImageSubresourceLayers layers, int mip) {
        layers.aspectMask(COLOR_ASPECT);
        layers.mipLevel(mip);
        layers.baseArrayLayer(0);
        layers.layerCount(1);

        return layers;
    }

    @Shadow
    @Final
    private VkQueue presentQueue;

    @Shadow
    private SurfaceException eatenException;

    @Shadow
    private boolean swapchainSuboptimal;

    @Inject(method = {"close", "configure", "acquireNextTexture"}, at = @At("HEAD"))
    private void txoptimizations$drainPresentThread(CallbackInfo ci) {
        PresentThread.drain();
    }

    @Inject(method = {"close", "configure"}, at = @At("HEAD"))
    private void txoptimizations$discardAcquired(CallbackInfo ci) {
        if (this.currentImageIndex == -1)
            return;

        try (VulkanQueue.Submission submission = this.device.graphicsQueue().beginSubmit()) {
            submission.waitSemaphore(this.acquireSemaphores[this.currentAcquireSemaphore], 0L, ALL_COMMANDS);
        }

        this.currentImageIndex = -1;
    }

    @Inject(method = "isSuboptimal", at = @At("HEAD"))
    private void txoptimizations$drainBeforeSuboptimal(CallbackInfoReturnable<Boolean> cir) {
        PresentThread.drain();
    }

    @ModifyArg(method = "configure", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkSwapchainCreateInfoKHR;minImageCount(I)Lorg/lwjgl/vulkan/VkSwapchainCreateInfoKHR;"))
    private int txoptimizations$spareImmediateImage(int imageCount, @Local(argsOnly = true) GpuSurface.Configuration config, @Local VkSurfaceCapabilitiesKHR capabilities) {
        if (config.presentMode() != GpuSurface.PresentMode.IMMEDIATE)
            return imageCount;

        int maxImageCount = capabilities.maxImageCount();

        if (maxImageCount != 0 && imageCount + 1 > maxImageCount)
            return imageCount;

        return imageCount + 1;
    }

    @Inject(method = "present", at = @At("HEAD"), cancellable = true)
    private void txoptimizations$handOffPresent(CallbackInfo ci) {
        if (!PresentThread.isCapturing()) {
            PresentThread.drain();

            return;
        }

        if (this.swapchainOutOfDate)
            throw new IllegalStateException("Attempt to use out of date swapchain");

        long semaphore  = this.presentSemaphores[this.currentImageIndex];
        long frameChain = this.swapchain;
        int  imageIndex = this.currentImageIndex;

        this.currentImageIndex = -1;
        PresentThread.capture(() -> this.txoptimizations$queuePresent(semaphore, frameChain, imageIndex));
        ci.cancel();
    }

    @Unique
    private void txoptimizations$queuePresent(long semaphore, long frameChain, int imageIndex) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPresentInfoKHR presentInfo = VkPresentInfoKHR.calloc(stack).sType$Default();

            presentInfo.pWaitSemaphores(stack.longs(semaphore));
            presentInfo.swapchainCount(1);
            presentInfo.pSwapchains(stack.longs(frameChain));
            presentInfo.pImageIndices(stack.ints(imageIndex));

            int result = KHRSwapchain.vkQueuePresentKHR(this.presentQueue, presentInfo);

            if (result == KHRSwapchain.VK_ERROR_OUT_OF_DATE_KHR) {
                this.swapchainSuboptimal = true;
                this.swapchainOutOfDate  = true;
                this.eatenException      = new SurfaceException("Failed to present image, swapchain out of date");
            } else if (result == KHRSwapchain.VK_SUBOPTIMAL_KHR) {
                this.swapchainSuboptimal = true;
            } else {
                VulkanUtils.crashIfFailure(this.device, result, "Failed to present image");
            }
        }
    }
}
