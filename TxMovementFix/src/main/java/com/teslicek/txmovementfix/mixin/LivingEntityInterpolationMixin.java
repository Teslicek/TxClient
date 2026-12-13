package com.teslicek.txmovementfix.mixin;

import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({LivingEntity.class, Player.class})
public abstract class LivingEntityInterpolationMixin {

    @Inject(method = "createInterpolationHandler", at = @At("HEAD"), cancellable = true)
    private void txmovementfix$useLegacyInterpolation(CallbackInfoReturnable<InterpolationHandler> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;

        if (!entity.level().isClientSide())
            return;

        cir.setReturnValue(LinearInterpolationHandler.create(entity));
    }
}
