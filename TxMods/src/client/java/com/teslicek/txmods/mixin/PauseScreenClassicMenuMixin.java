package com.teslicek.txmods.mixin;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.ui.ClassicPauseMenu;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LayoutSettings;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(PauseScreen.class)
public class PauseScreenClassicMenuMixin {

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
}
