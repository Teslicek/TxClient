package com.teslicek.txmovementfix.mixin;

import com.teslicek.txmovementfix.LocalSwing;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntitySwingMixin {

    @Shadow
    @Final
    private LivingEntity.SwingState swingState;

    @Shadow
    private int getModifiedSwingDuration(SwingAnimation swingAnimation) {
        throw new AssertionError();
    }

    @Inject(method = "baseTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity$SwingState;tick()V"))
    private void txmovementfix$followHeldItemSwing(CallbackInfo ci) {
        if (!((Object) this instanceof LocalPlayer player))
            return;

        LivingEntity.SwingDescription swing = player.getCurrentSwing();

        if (swing == null)
            return;

        SwingAnimation heldAnimation = LocalSwing.animationOf(player.getItemInHand(swing.hand()));
        LivingEntity.SwingDescription heldSwing = new LivingEntity.SwingDescription(swing.hand(), heldAnimation, this.getModifiedSwingDuration(heldAnimation));

        if (heldSwing.equals(swing))
            return;

        ((SwingStateAccessor) this.swingState).txmovementfix$setCurrentSwing(heldSwing);
    }
}
