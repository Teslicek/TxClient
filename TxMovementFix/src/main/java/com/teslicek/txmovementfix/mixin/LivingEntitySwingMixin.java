package com.teslicek.txmovementfix.mixin;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntitySwingMixin {

    @Shadow
    @Final
    private LivingEntity.SwingState swingState;

    @Shadow
    private int getModifiedSwingDuration(SwingAnimation swingAnimation) {
        throw new AssertionError();
    }

    @Inject(method = "swing", at = @At("HEAD"), cancellable = true)
    private void txmovementfix$swingWithHeldItem(InteractionHand hand, SwingAnimation animation, boolean sendToSwingingEntity, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;

        if (!entity.level().isClientSide())
            return;

        SwingAnimation held = this.txmovementfix$heldAnimation(hand);

        if (held.equals(animation))
            return;

        cir.setReturnValue(entity.swing(hand, held, sendToSwingingEntity));
    }

    @Inject(method = "baseTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity$SwingState;tick()V"))
    private void txmovementfix$followHeldItemSwing(CallbackInfo ci) {
        LivingEntity                  entity = (LivingEntity) (Object) this;
        LivingEntity.SwingDescription swing  = entity.getCurrentSwing();

        if (swing == null || !entity.level().isClientSide())
            return;

        SwingAnimation                held      = this.txmovementfix$heldAnimation(swing.hand());
        LivingEntity.SwingDescription heldSwing = new LivingEntity.SwingDescription(swing.hand(), held, this.getModifiedSwingDuration(held));

        if (heldSwing.equals(swing))
            return;

        ((SwingStateAccessor) this.swingState).txmovementfix$setCurrentSwing(heldSwing);
    }

    @Unique
    private SwingAnimation txmovementfix$heldAnimation(InteractionHand hand) {
        return ((LivingEntity) (Object) this).getItemInHand(hand).getAttackAnimation();
    }
}
