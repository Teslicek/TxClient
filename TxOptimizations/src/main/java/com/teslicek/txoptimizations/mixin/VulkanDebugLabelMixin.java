package com.teslicek.txoptimizations.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanDebug;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanDebug.Enabled.class)
public abstract class VulkanDebugLabelMixin {

    @Unique
    private static final boolean LABELS = Boolean.getBoolean("txoptimizations.gpuLabels");

    @Inject(method = {"beginDebugGroup", "endDebugGroup", "setObjectName(Lorg/lwjgl/vulkan/VkDevice;IJLjava/lang/String;)V", "setObjectName(Lorg/lwjgl/vulkan/VkDevice;IJLjava/util/function/Supplier;)V"}, at = @At("HEAD"), cancellable = true, require = 4)
    private void txoptimizations$skipLabels(CallbackInfo ci) {
        if (!LABELS)
            ci.cancel();
    }
}
