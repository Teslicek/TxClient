package com.teslicek.txmovementfix.mixin;

import com.teslicek.txmovementfix.KnockbackRecorder;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerSprintSentMixin {

    @Shadow
    private boolean wasSprinting;

    @Inject(method = "sendIsSprintingIfNeeded", at = @At("TAIL"))
    private void txmovementfix$recordSprintSent(CallbackInfo ci) {
        KnockbackRecorder.onSprintSent(this.wasSprinting);
    }
}
