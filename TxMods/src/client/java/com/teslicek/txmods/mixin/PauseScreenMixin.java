package com.teslicek.txmods.mixin;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.ui.ClassicPauseMenu;
import com.teslicek.txmods.ui.ScreenWidgets;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.FriendsButton;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LayoutSettings;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.reporting.DraftIconButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin {

    @Redirect(
        method = "createPauseMenu",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/layouts/GridLayout$RowHelper;addChild(Lnet/minecraft/client/gui/layouts/LayoutElement;ILnet/minecraft/client/gui/layouts/LayoutSettings;)Lnet/minecraft/client/gui/layouts/LayoutElement;",
            ordinal = 1
        )
    )
    private LayoutElement txmods$replaceIconRow(
        GridLayout.RowHelper rowHelper,
        LayoutElement element,
        int columns,
        LayoutSettings settings
    ) {
        if (!TxModsConfig.enabled(Tweak.CLASSIC_PAUSE_MENU))
            return rowHelper.addChild(element, columns, settings);

        return ClassicPauseMenu.replaceIconRow(
            (PauseScreen) (Object) this,
            (PauseScreenAccess) (Object) this,
            rowHelper,
            element
        );
    }

    @Redirect(
        method = "createPauseMenu",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/Optional;ifPresent(Ljava/util/function/Consumer;)V",
            ordinal = 0
        )
    )
    @SuppressWarnings("unchecked")
    private void txmods$skipDuplicatePauseMenuAddition(Optional<?> optional, Consumer<?> consumer) {
        if (!TxModsConfig.enabled(Tweak.CLASSIC_PAUSE_MENU))
            ((Optional<Object>) optional).ifPresent((Consumer<Object>) consumer);
    }

    @Redirect(
        method = "createPauseMenu",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/layouts/GridLayout$RowHelper;addChild(Lnet/minecraft/client/gui/layouts/LayoutElement;I)Lnet/minecraft/client/gui/layouts/LayoutElement;"
        )
    )
    private LayoutElement txmods$replaceFullWidthOptionsRow(
        GridLayout.RowHelper rowHelper,
        LayoutElement element,
        int columns
    ) {
        if (!TxModsConfig.enabled(Tweak.CLASSIC_PAUSE_MENU) || !ClassicPauseMenu.isVanillaFullWidthOptionsButton(element))
            return rowHelper.addChild(element, columns);

        ClassicPauseMenu.addMultiplayerOptionsRow(
            (PauseScreen) (Object) this,
            (PauseScreenAccess) (Object) this,
            rowHelper
        );

        return element;
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void txmods$removeStrayPauseMenuButtons(CallbackInfo ci) {
        if (!TxModsConfig.enabled(Tweak.CLASSIC_PAUSE_MENU))
            return;

        PauseScreen screen = (PauseScreen) (Object) this;

        if (!screen.showsPauseMenu())
            return;

        ScreenWidgets.removeIf(screen, child -> child instanceof SpriteIconButton && !(child instanceof DraftIconButton)
            || child instanceof FriendsButton
            || child instanceof AbstractWidget && child.getClass().getName().contains("modmenu"));
    }
}
