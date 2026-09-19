package com.teslicek.txmods.mixin;

import com.teslicek.txmods.freecam.Freecam;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class FreecamTurnMixin {

    @Inject(method = "turn(DD)V", at = @At("HEAD"), cancellable = true)
    private void txmods$redirectTurnToFreecam(double xo, double yo, CallbackInfo ci) {
        if (!Freecam.isActive())
            return;

        if ((Object) this != Minecraft.getInstance().player)
            return;

        Freecam.addLook((float) xo * 0.15F, (float) yo * 0.15F);
        ci.cancel();
    }
}
