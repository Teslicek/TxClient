package com.teslicek.txmods.mixin;

import com.teslicek.txmods.shulkerbox.ShulkerLockScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(AbstractWidget.class)
public abstract class AbstractWidgetShulkerLockMixin {

    @ModifyArg(method = "extractTooltipForNextRenderPass", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/WidgetTooltipHolder;refreshTooltipForNextRenderPass(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIZZLnet/minecraft/client/gui/navigation/ScreenRectangle;)V"), index = 1)
    private int txmods$lockedTooltipX(int mouseX) {
        ShulkerLockScreen screen = this.txmods$lockingScreen();

        return screen == null ? mouseX : screen.txmods$lockedX();
    }

    @ModifyArg(method = "extractTooltipForNextRenderPass", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/WidgetTooltipHolder;refreshTooltipForNextRenderPass(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIZZLnet/minecraft/client/gui/navigation/ScreenRectangle;)V"), index = 2)
    private int txmods$lockedTooltipY(int mouseY) {
        ShulkerLockScreen screen = this.txmods$lockingScreen();

        return screen == null ? mouseY : screen.txmods$lockedY();
    }

    @Unique
    private @Nullable ShulkerLockScreen txmods$lockingScreen() {
        if (!((Object) this instanceof SlotWidget widget) || !(Minecraft.getInstance().gui.screen() instanceof ShulkerLockScreen screen) || screen.txmods$lockedSlot() != widget.slot())
            return null;

        return screen;
    }
}
