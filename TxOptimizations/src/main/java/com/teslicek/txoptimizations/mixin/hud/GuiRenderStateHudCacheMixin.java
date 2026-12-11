package com.teslicek.txoptimizations.mixin.hud;

import com.teslicek.txoptimizations.gpu.HudProfile;
import com.teslicek.txoptimizations.hud.HudCache;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.client.renderer.state.gui.ScreenArea;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiRenderState.class)
public abstract class GuiRenderStateHudCacheMixin {

    @Inject(method = "addText", at = @At("HEAD"), cancellable = true)
    private void txoptimizations$deferText(GuiTextRenderState text, CallbackInfo ci) {
        this.txoptimizations$deferUncached(text, ci);
    }

    @Inject(method = "addPicturesInPictureState", at = @At("HEAD"), cancellable = true)
    private void txoptimizations$deferPicture(PictureInPictureRenderState picture, CallbackInfo ci) {
        if (!HudCache.isRendering())
            return;

        if (!HudCache.isCurrentUncached())
            HudCache.uncacheCurrent();

        HudCache.defer(picture);
        ci.cancel();
    }

    @Inject(method = "addItem", at = @At("HEAD"), cancellable = true)
    private void txoptimizations$deferItem(GuiItemRenderState item, CallbackInfo ci) {
        this.txoptimizations$deferUncached(item, ci);
    }

    @Inject(method = "addGuiElement", at = @At("HEAD"), cancellable = true)
    private void txoptimizations$deferElement(GuiElementRenderState element, CallbackInfo ci) {
        if (!HudCache.isRendering())
            return;

        if (!HudCache.isCurrentUncached()) {
            ScreenRectangle bounds = element.bounds();

            HudCache.checkBlend(element.pipeline().pipeline());
            HudProfile.record(element, bounds);
            HudCache.include(bounds);

            return;
        }

        HudCache.defer(element);
        ci.cancel();
    }

    @ModifyVariable(method = "addBlitToCurrentLayer", at = @At("HEAD"), argsOnly = true)
    private BlitRenderState txoptimizations$includeBlit(BlitRenderState blit) {
        if (!HudCache.isRendering())
            return blit;

        ScreenRectangle bounds = blit.bounds();

        HudProfile.record(blit, bounds);
        HudCache.include(bounds);

        return blit;
    }

    @Unique
    private void txoptimizations$deferUncached(ScreenArea submission, CallbackInfo ci) {
        if (!HudCache.isRendering())
            return;

        if (!HudCache.isCurrentUncached()) {
            ScreenRectangle bounds = submission.bounds();

            HudProfile.record(submission, bounds);
            HudCache.include(bounds);

            return;
        }

        HudCache.defer(submission);
        ci.cancel();
    }
}
