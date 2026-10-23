package com.teslicek.txmods.mixin;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.ui.ScreenWidgets;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.FriendsButton;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PauseScreen.class)
public class PauseScreenPauseMenuCleanupMixin {

    @Inject(method = "init", at = @At("TAIL"))
    private void txmods$removeStrayPauseMenuButtons(CallbackInfo ci) {
        if (!TxModsConfig.enabled(Tweak.CLASSIC_PAUSE_MENU))
            return;

        PauseScreen screen = (PauseScreen) (Object) this;

        if (!screen.showsPauseMenu())
            return;

        ScreenWidgets.removeIf(screen, child -> child instanceof SpriteIconButton
            || child instanceof FriendsButton
            || child instanceof AbstractWidget && child.getClass().getName().contains("modmenu"));
    }
}
