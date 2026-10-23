package com.teslicek.txmods.mixin;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.ui.ScreenWidgets;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public class RemoveUselessButtonsTitleScreenMixin {

    @Inject(method = "init", at = @At("TAIL"))
    private void txmods$stripTitleCreditsFooter(CallbackInfo ci) {
        if (!TxModsConfig.enabled(Tweak.CLEAN_SCREENS))
            return;

        Component credits = Component.translatable("title.credits");

        ScreenWidgets.removeIf((Screen) (Object) this, child -> child instanceof AbstractWidget widget && credits.equals(widget.getMessage()));
    }
}
