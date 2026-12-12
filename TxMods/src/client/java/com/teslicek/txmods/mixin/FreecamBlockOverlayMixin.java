package com.teslicek.txmods.mixin;

import com.teslicek.txmods.freecam.Freecam;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelExtractor.class)
public class FreecamBlockOverlayMixin {

    @Inject(method = "getViewBlockingState", at = @At("HEAD"), cancellable = true, require = 1)
    private static void txmods$noBlockOverlayInFreecam(LocalPlayer player, Frustum frustum, CallbackInfoReturnable<BlockState> cir) {
        if (Freecam.isActive())
            cir.setReturnValue(null);
    }
}
