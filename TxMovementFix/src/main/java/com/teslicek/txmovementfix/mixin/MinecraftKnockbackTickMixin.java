package com.teslicek.txmovementfix.mixin;

import com.teslicek.txmovementfix.KnockbackRecorder;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftKnockbackTickMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void txmovementfix$trackKnockback(CallbackInfo ci) {
        KnockbackRecorder.tick((Minecraft) (Object) this);
    }
}
