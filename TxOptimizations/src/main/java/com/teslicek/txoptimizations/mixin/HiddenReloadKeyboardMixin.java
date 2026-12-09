package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.teslicek.txoptimizations.HiddenReload;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.gui.screens.Overlay;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyboardHandler.class)
public abstract class HiddenReloadKeyboardMixin {

    @ModifyExpressionValue(method = {"charTyped", "textEditing"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;overlay()Lnet/minecraft/client/gui/screens/Overlay;"), require = 2)
    private @Nullable Overlay txoptimizations$passHiddenReload(@Nullable Overlay overlay) {
        return HiddenReload.inputOverlay(overlay);
    }
}
