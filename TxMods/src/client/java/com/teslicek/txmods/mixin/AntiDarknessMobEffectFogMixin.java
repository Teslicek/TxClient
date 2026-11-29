package com.teslicek.txmods.mixin;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import net.minecraft.client.renderer.fog.environment.MobEffectFogEnvironment;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MobEffectFogEnvironment.class)
public class AntiDarknessMobEffectFogMixin {

    @Inject(method = "isApplicable", at = @At("HEAD"), cancellable = true)
    private void txmods$disableBlindnessAndDarknessFog(FogType fogType, Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!TxModsConfig.enabled(Tweak.ANTI_DARKNESS))
            return;

        cir.setReturnValue(false);
    }
}
