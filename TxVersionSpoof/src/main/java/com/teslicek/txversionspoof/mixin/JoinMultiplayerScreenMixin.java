package com.teslicek.txversionspoof.mixin;

import com.teslicek.txversionspoof.SpoofSettings;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(JoinMultiplayerScreen.class)
public abstract class JoinMultiplayerScreenMixin extends Screen {

    @Unique
    private static final Component LABEL = Component.literal("Spoof 1.21.11");

    @Unique
    private static final int MARGIN = 5;

    @Unique
    private static final int WIDTH = 120;

    @Unique
    private static final int HEIGHT = 20;

    protected JoinMultiplayerScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void txversionspoof$addToggle(CallbackInfo ci) {
        this.addRenderableWidget(CycleButton.onOffBuilder(SpoofSettings.enabled()).create(MARGIN, MARGIN, WIDTH, HEIGHT, LABEL, (button, enabled) -> SpoofSettings.setEnabled(enabled)));
    }
}
