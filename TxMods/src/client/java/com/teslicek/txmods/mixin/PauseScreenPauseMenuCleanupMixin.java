package com.teslicek.txmods.mixin;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.FriendsButton;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PauseScreen.class)
public class PauseScreenPauseMenuCleanupMixin {

    private static final int HALF_BUTTON_WIDTH = 98;

    private static final int FULL_BUTTON_WIDTH = 204;

    @Inject(method = "createPauseMenu", at = @At("RETURN"))
    private void txmods$removeStrayPauseMenuButtonsAfterBuild(CallbackInfo ci) {
        txmods$removeStrayPauseMenuButtons();
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void txmods$removeStrayPauseMenuButtonsOnInit(CallbackInfo ci) {
        txmods$removeStrayPauseMenuButtons();
    }

    private void txmods$removeStrayPauseMenuButtons() {
        PauseScreen screen = (PauseScreen) (Object) this;

        if (!screen.showsPauseMenu())
            return;

        PauseScreenAccess access = (PauseScreenAccess) (Object) this;
        boolean hasCustomAddition = access.txmods$getCustomAdditions().isPresent();

        ScreenRemoveInvoker remove = (ScreenRemoveInvoker) screen;
        List<GuiEventListener> toRemove = new ArrayList<>();

        for (GuiEventListener child : screen.children()) {
            if (child instanceof SpriteIconButton || child instanceof FriendsButton) {
                toRemove.add(child);
                continue;
            }

            if (!(child instanceof AbstractWidget widget))
                continue;

            if (!hasCustomAddition || widget.getWidth() <= HALF_BUTTON_WIDTH)
                continue;

            if (!child.getClass().getName().contains("modmenu"))
                continue;

            if (widget.getWidth() >= FULL_BUTTON_WIDTH)
                toRemove.add(child);
        }

        for (GuiEventListener child : toRemove)
            remove.txmods$invokeRemove(child);
    }
}
