package com.teslicek.txmovementfix.mixin;

import com.teslicek.txmovementfix.LocalSwing;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftSwingKindMixin {

    @Inject(method = "startAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getAttackAnimation()Lnet/minecraft/world/item/component/SwingAnimation;"))
    private void txmovementfix$attackSwing(CallbackInfoReturnable<Boolean> cir) {
        LocalSwing.setAttack(true);
    }

    @Inject(method = "continueAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getAttackAnimation()Lnet/minecraft/world/item/component/SwingAnimation;"))
    private void txmovementfix$continuedAttackSwing(boolean down, CallbackInfo ci) {
        LocalSwing.setAttack(true);
    }

    @Inject(method = "startUseItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getInteractAnimation()Lnet/minecraft/world/item/component/SwingAnimation;"))
    private void txmovementfix$interactSwing(CallbackInfo ci) {
        LocalSwing.setAttack(false);
    }
}
