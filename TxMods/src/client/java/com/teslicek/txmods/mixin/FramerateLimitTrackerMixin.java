package com.teslicek.txmods.mixin;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FramerateLimitTracker.class)
public class FramerateLimitTrackerMixin {

    private static final int  ICONIFIED_FPS    = 1;
    private static final int  UNFOCUSED_FPS    = 5;
    private static final int  AFK_FPS          = 5;
    private static final long AFK_THRESHOLD_MS = 30_000L;

    @Inject(method = "getFramerateLimit", at = @At("HEAD"), cancellable = true)
    private void txmods$override(CallbackInfoReturnable<Integer> cir) {
        Minecraft mc = Minecraft.getInstance();

        if (mc == null)
            return;

        Window window = mc.getWindow();

        if (window == null)
            return;

        if (window.isIconified()) {
            cir.setReturnValue(ICONIFIED_FPS);
            return;
        }

        if (!window.isFocused() && !txmods$isCursorOverWindow(window)) {
            cir.setReturnValue(UNFOCUSED_FPS);
            return;
        }

        long latestInputTime = ((FramerateLimitTrackerAccessor) this).txmods$getLatestInputTime();
        long idleMs          = Util.getMillis() - latestInputTime;

        if (idleMs > AFK_THRESHOLD_MS)
            cir.setReturnValue(AFK_FPS);
    }

    private static boolean txmods$isCursorOverWindow(Window window) {
        return GLFW.glfwGetWindowAttrib(window.handle(), GLFW.GLFW_HOVERED) == GLFW.GLFW_TRUE;
    }
}
