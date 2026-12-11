package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.teslicek.txmods.FramerateLimit;
import net.minecraft.client.gui.components.debug.DebugEntryFps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DebugEntryFps.class)
public abstract class DebugEntryFpsFramerateMixin {

    @ModifyExpressionValue(method = "display", at = @At(value = "CONSTANT", args = "intValue=260"), require = 1)
    private int txmods$unlimitedFramerate(int unlimited) {
        return FramerateLimit.UNLIMITED;
    }
}
