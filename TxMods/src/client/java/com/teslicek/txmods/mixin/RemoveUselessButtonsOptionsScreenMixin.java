package com.teslicek.txmods.mixin;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.ui.ScreenWidgets;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OptionsScreen.class)
public class RemoveUselessButtonsOptionsScreenMixin {

    @Inject(method = "init", at = @At("TAIL"))
    private void txmods$stripTelemetryAndCredits(CallbackInfo ci) {
        if (!TxModsConfig.enabled(Tweak.CLEAN_SCREENS))
            return;

        Component telemetry = Component.translatable("options.telemetry");
        Component credits   = Component.translatable("options.credits_and_attribution");

        ScreenWidgets.removeIf((Screen) (Object) this, child -> child instanceof AbstractWidget widget
            && (telemetry.equals(widget.getMessage()) || credits.equals(widget.getMessage())));
    }
}
