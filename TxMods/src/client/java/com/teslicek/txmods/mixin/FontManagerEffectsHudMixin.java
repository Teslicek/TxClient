package com.teslicek.txmods.mixin;

import com.teslicek.txmods.TxEffectsHud;
import net.minecraft.client.gui.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FontManager.class)
public abstract class FontManagerEffectsHudMixin {

    @Inject(method = {"apply", "updateOptions"}, at = @At("TAIL"))
    private void txmods$dropEffectText(CallbackInfo ci) {
        TxEffectsHud.fontsChanged();
    }
}
