package com.teslicek.txmods.mixin;

import com.teslicek.txmods.TxArmorHud;
import com.teslicek.txmods.TxEffectsHud;
import com.teslicek.txmods.TxMinimapHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public class GuiHudMixin {

    @Inject(method = "extractItemHotbar", at = @At("TAIL"))
    private void txmods$drawArmorHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        TxArmorHud.render(graphics, deltaTracker);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void txmods$drawOverlays(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        TxEffectsHud.render(graphics);
        TxMinimapHud.render(graphics, deltaTracker);
    }

    @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
    private void txmods$hideVanillaCompactEffects(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        ci.cancel();
    }
}
