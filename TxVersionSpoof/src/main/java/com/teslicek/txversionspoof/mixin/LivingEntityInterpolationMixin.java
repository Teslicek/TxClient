package com.teslicek.txversionspoof.mixin;

import com.teslicek.txversionspoof.SpoofSettings;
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
    private void txversionspoof$useLegacyInterpolation(CallbackInfoReturnable<InterpolationHandler> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;

        if (!SpoofSettings.movement() || !entity.level().isClientSide())
            return;

        cir.setReturnValue(LinearInterpolationHandler.create(entity));
    }
}
