package com.teslicek.txmods.mixin;

import com.teslicek.txmods.freecam.Freecam;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class FreecamInteractionMixin {

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void txmods$blockAttackInFreecam(CallbackInfoReturnable<Boolean> cir) {
        if (Freecam.isActive())
            cir.setReturnValue(false);
    }

    @Inject(method = "continueAttack(Z)V", at = @At("HEAD"), cancellable = true)
    private void txmods$blockContinueAttackInFreecam(boolean down, CallbackInfo ci) {
        if (Freecam.isActive())
            ci.cancel();
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void txmods$blockUseItemInFreecam(CallbackInfo ci) {
        if (Freecam.isActive())
            ci.cancel();
    }

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void txmods$pauseInventoryActionsInFreecam(CallbackInfo ci) {
        if (!Freecam.isActive())
            return;

        Options options = ((Minecraft) (Object) this).options;
        txmods$drainClicks(options.keyInventory);
        txmods$drainClicks(options.keyDrop);
        txmods$drainClicks(options.keySwapOffhand);
        txmods$drainClicks(options.keyPickItem);
    }

    @Unique
    private static void txmods$drainClicks(KeyMapping key) {
        while (key.consumeClick()) {
        }
    }
}
