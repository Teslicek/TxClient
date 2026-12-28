package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.WidgetTooltipHolder;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WidgetTooltipHolder.class)
public abstract class WidgetTooltipHolderClassicMenusMixin {

    @ModifyExpressionValue(method = "refreshTooltipForNextRenderPass", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/Tooltip;besideCursor()Z"))
    private boolean txmods$creativeTooltipAtCursor(boolean besideCursor) {
        return besideCursor || TxModsConfig.enabled(Tweak.CLASSIC_MENUS) && Minecraft.getInstance().gui.screen() instanceof CreativeModeInventoryScreen;
    }
}
