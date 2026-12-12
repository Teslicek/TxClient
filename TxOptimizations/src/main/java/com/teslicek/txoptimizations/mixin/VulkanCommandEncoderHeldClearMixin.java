package com.teslicek.txoptimizations.mixin;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.teslicek.txoptimizations.HeldClear;
import java.nio.ByteBuffer;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VulkanCommandEncoder.class)
public abstract class VulkanCommandEncoderHeldClearMixin {

    @Inject(method = "clearColorTexture", at = @At("HEAD"), cancellable = true)
    private void txoptimizations$skipHeldClear(GpuTexture colorTexture, Vector4fc clearColor, CallbackInfo ci) {
        if (clearColor.equals(((HeldClear) colorTexture).txoptimizations$heldClear()))
            ci.cancel();
    }

    @Inject(method = "clearColorTexture", at = @At("RETURN"))
    private void txoptimizations$rememberClear(GpuTexture colorTexture, Vector4fc clearColor, CallbackInfo ci) {
        ((HeldClear) colorTexture).txoptimizations$setHeldClear(new Vector4f(clearColor));
    }

    @Inject(method = "clearColorTextureUnsynced", at = @At("HEAD"))
    private void txoptimizations$forgetCleared(MemoryStack stack, GpuTexture colorTexture, Vector4fc clearColor, CallbackInfo ci) {
        txoptimizations$forget(colorTexture);
    }

    @Inject(method = "createRenderPass", at = @At("HEAD"))
    private void txoptimizations$forgetAttachments(RenderPassDescriptor descriptor, CallbackInfoReturnable<?> cir) {
        for (RenderPassDescriptor.Attachment attachment : descriptor.attachments())
            txoptimizations$forget(attachment.textureView().texture());
    }

    @Inject(method = "clearColorAndDepthTextures(Lcom/mojang/renderpearl/api/textures/GpuTexture;Lorg/joml/Vector4fc;Lcom/mojang/renderpearl/api/textures/GpuTexture;D)V", at = @At("HEAD"))
    private void txoptimizations$forgetColorAndDepth(GpuTexture colorTexture, Vector4fc clearColor, GpuTexture depthTexture, double clearDepth, CallbackInfo ci) {
        txoptimizations$forget(colorTexture);
    }

    @Inject(method = "writeToTexture", at = @At("HEAD"))
    private void txoptimizations$forgetWritten(GpuTexture texture, ByteBuffer data, int mipLevel, int depthOrLayer, int destX, int destY, int width, int height, CallbackInfo ci) {
        txoptimizations$forget(texture);
    }

    @Inject(method = "copyBufferToTexture", at = @At("HEAD"))
    private void txoptimizations$forgetCopied(GpuBufferSlice source, int sourceOffsetX, int sourceOffsetY, int sourceWidth, int sourceHeight, GpuTexture destination, int mipLevel, int depthOrLayer, int destX, int destY, int width, int height, CallbackInfo ci) {
        txoptimizations$forget(destination);
    }

    @Inject(method = "copyTextureToTexture", at = @At("HEAD"))
    private void txoptimizations$forgetCopiedTexture(GpuTexture first, GpuTexture second, int mipLevel, int destX, int destY, int sourceX, int sourceY, int width, int height, CallbackInfo ci) {
        txoptimizations$forget(first);
        txoptimizations$forget(second);
    }

    @Unique
    private static void txoptimizations$forget(GpuTexture texture) {
        ((HeldClear) texture).txoptimizations$setHeldClear(null);
    }
}
