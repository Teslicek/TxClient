package com.teslicek.txmods.mixin;

import com.teslicek.txmods.TxFullbrightClient;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public class FullbrightEntityLightMixin {

    @Inject(method = "getPackedLightCoords", at = @At("HEAD"), cancellable = true)
    private void txmods$skipEntityLightLookup(Entity entity, float partialTick, CallbackInfoReturnable<Integer> cir) {
        if (TxFullbrightClient.isEnabled())
            cir.setReturnValue(LightCoordsUtil.FULL_BRIGHT);
    }
}
