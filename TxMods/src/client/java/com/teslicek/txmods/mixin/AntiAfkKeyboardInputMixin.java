package com.teslicek.txmods.mixin;

import com.teslicek.txmods.antiafk.AntiAfk;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class AntiAfkKeyboardInputMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void txmods$nudgeWhileAfk(CallbackInfo ci) {
        AntiAfk.applyInput((ClientInputAccessor) (Object) this);
    }
}
