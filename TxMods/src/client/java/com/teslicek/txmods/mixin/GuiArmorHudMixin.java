package com.teslicek.txmods.mixin;

import com.teslicek.txmods.TxArmorHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public class GuiArmorHudMixin {

    @Inject(method = "extractItemHotbar", at = @At("TAIL"))
    private void txmods$drawArmorHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        TxArmorHud.render(graphics, deltaTracker);
    }
}
