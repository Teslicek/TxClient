package com.teslicek.txmods.mixin;

import com.teslicek.txmods.SpectatedPlayer;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxArmorHud;
import com.teslicek.txmods.TxEffectsHud;
import com.teslicek.txmods.TxMinimapHud;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.TxVoiceHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Hud.class)
public class GuiHudMixin {

    @Inject(method = "extractItemHotbar", at = @At("TAIL"))
    private void txmods$drawArmorHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (TxModsConfig.enabled(Tweak.ARMOR_HUD))
            TxArmorHud.render(graphics, deltaTracker);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void txmods$drawOverlays(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (TxModsConfig.enabled(Tweak.EFFECTS_HUD))
            TxEffectsHud.render(graphics);

        TxMinimapHud.render(graphics, deltaTracker);
        TxVoiceHud.render(graphics);
    }

    @Inject(method = "canRenderCrosshairForSpectator", at = @At("HEAD"), cancellable = true)
    private void txmods$crosshairWhileSpectatingPlayer(HitResult hitResult, CallbackInfoReturnable<Boolean> cir) {
        if (TxModsConfig.enabled(Tweak.CROSSHAIR_TARGET_OUTLINE) && SpectatedPlayer.of(Minecraft.getInstance()) != null)
            cir.setReturnValue(true);
    }

    @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
    private void txmods$hideVanillaCompactEffects(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (TxModsConfig.enabled(Tweak.EFFECTS_HUD))
            ci.cancel();
    }
}
