package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.teslicek.txoptimizations.HiddenReload;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Overlay;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
public abstract class HiddenReloadGuiMixin {

    @ModifyExpressionValue(method = {"isPausing", "handleKeybinds"}, at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Gui;overlay:Lnet/minecraft/client/gui/screens/Overlay;", opcode = Opcodes.GETFIELD), require = 3)
    private @Nullable Overlay txoptimizations$passHiddenReload(@Nullable Overlay overlay) {
        return HiddenReload.inputOverlay(overlay);
    }
}
