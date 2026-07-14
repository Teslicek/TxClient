package com.teslicek.txmods.mixin;

import com.teslicek.txmods.TxMinimapHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public class GuiMinimapMixin {

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void txmods$drawMinimap(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        TxMinimapHud.render(graphics, deltaTracker);
    }
}
