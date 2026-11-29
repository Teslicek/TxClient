package com.teslicek.txmods.mixin;

import com.teslicek.txmods.NoJumpDelay;
import com.teslicek.txmods.antiafk.AntiAfk;
import com.teslicek.txmods.freecam.Freecam;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void txmods$freezeInputInFreecam(CallbackInfo ci) {
        if (!Freecam.isActive())
            return;

        ClientInputAccessor self = (ClientInputAccessor) (Object) this;
        self.txmods$setKeyPresses(Input.EMPTY);
        self.txmods$setMoveVector(Vec2.ZERO);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void txmods$nudgeWhileAfk(CallbackInfo ci) {
        AntiAfk.applyInput((ClientInputAccessor) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void txmods$tapHeldJump(CallbackInfo ci) {
        NoJumpDelay.applyInput((ClientInput) (Object) this);
    }
}
