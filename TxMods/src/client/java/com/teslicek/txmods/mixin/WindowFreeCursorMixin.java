package com.teslicek.txmods.mixin;

import com.mojang.blaze3d.platform.Window;
import org.lwjgl.sdl.SDLVideo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Window.class)
public abstract class WindowFreeCursorMixin {

    @Redirect(
        method = "updateWindowMouseGrab",
        at = @At(
            value = "INVOKE",
            target = "Lorg/lwjgl/sdl/SDLVideo;SDL_SetWindowMouseGrab(JZ)Z"
        )
    )
    private boolean txmods$neverConfineCursor(long window, boolean grabbed) {
        return SDLVideo.SDL_SetWindowMouseGrab(window, false);
    }
}
