package com.teslicek.txmods.mixin;

import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
public abstract class WindowAutoIconifyMixin {

    @Shadow
    public abstract long handle();

    @Inject(method = "setMode", at = @At("TAIL"))
    private void txmods$afterSetMode(CallbackInfo ci) {
        long h = this.handle();

        if (h == 0L)
            throw new IllegalStateException("TxFullscreen: GLFW window handle is zero.");

        GLFW.glfwSetWindowAttrib(h, GLFW.GLFW_AUTO_ICONIFY, GLFW.GLFW_TRUE);
    }
}
