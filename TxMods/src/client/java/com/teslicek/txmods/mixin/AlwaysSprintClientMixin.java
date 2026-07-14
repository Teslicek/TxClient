package com.teslicek.txmods.mixin;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyMapping.class)
public abstract class AlwaysSprintClientMixin {

    @Inject(method = "isDown", at = @At("HEAD"), cancellable = true)
    private void txmods$forceSprintHeld(CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();

        if (mc == null)
            return;

        if (mc.options == null)
            return;

        if ((Object) this != mc.options.keySprint)
            return;

        cir.setReturnValue(true);
    }
}
