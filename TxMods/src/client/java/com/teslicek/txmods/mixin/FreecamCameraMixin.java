package com.teslicek.txmods.mixin;

import com.teslicek.txmods.freecam.Freecam;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class FreecamCameraMixin {

    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "alignWithEntity(F)V", at = @At("TAIL"))
    private void txmods$freecamOverride(float partialTicks, CallbackInfo ci) {
        if (!Freecam.isActive())
            return;

        this.detached = true;
        this.setRotation(Freecam.getCamYaw(), Freecam.getCamPitch());
        this.setPosition(Freecam.getCamX(partialTicks), Freecam.getCamY(partialTicks), Freecam.getCamZ(partialTicks));
    }
}
