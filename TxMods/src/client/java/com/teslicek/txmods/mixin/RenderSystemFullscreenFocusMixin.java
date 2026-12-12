package com.teslicek.txmods.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.util.TimeSource;
import org.lwjgl.sdl.SDLHints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderSystem.class)
public abstract class RenderSystemFullscreenFocusMixin {

    @Inject(method = "initBackendSystem", at = @At("HEAD"))
    private static void txmods$keepFullscreenOnFocusLoss(CallbackInfoReturnable<TimeSource.NanoTimeSource> cir) {
        SDLHints.SDL_SetHint(SDLHints.SDL_HINT_VIDEO_MINIMIZE_ON_FOCUS_LOSS, "0");
    }
}
