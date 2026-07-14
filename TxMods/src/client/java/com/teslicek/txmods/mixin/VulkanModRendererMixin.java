package com.teslicek.txmods.mixin;

import com.teslicek.txmods.ReconfigFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.vulkanmod.vulkan.Renderer", remap = false)
public abstract class VulkanModRendererMixin {

    @Inject(method = "beginFrame", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void txmods$freezeDuringReconfig(CallbackInfo ci) {
        if (ReconfigFreeze.shouldFreeze())
            ci.cancel();
    }

    @Inject(method = "clearAttachments(I)V", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private static void txmods$skipClearDuringReconfig(int mask, CallbackInfo ci) {
        if (ReconfigFreeze.shouldFreeze())
            ci.cancel();
    }
}
