package com.teslicek.txmods.mixin;

import com.teslicek.txmods.shulkerbox.ShulkerBoxPreview;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenShulkerLockMixin {

    @Shadow
    @Nullable
    protected Slot hoveredSlot;

    @Shadow
    @Final
    protected AbstractContainerMenu menu;

    @Unique
    @Nullable
    private Slot txmods$lockedSlot = null;

    @Unique
    private int txmods$lockedX = 0;

    @Unique
    private int txmods$lockedY = 0;

    @Inject(method = "getHoveredSlot(DD)Lnet/minecraft/world/inventory/Slot;", at = @At("HEAD"), cancellable = true)
    private void txmods$forceFocusLockedSlot(double pointX, double pointY, CallbackInfoReturnable<Slot> cir) {
        Slot locked = this.txmods$lockedSlot;

        if (locked == null)
            return;

        if (!locked.hasItem() || !this.menu.slots.contains(locked) || !this.menu.getCarried().isEmpty()) {
            this.txmods$lockedSlot = null;
            return;
        }

        cir.setReturnValue(locked.isActive() ? locked : null);
    }

    @Redirect(method = "extractTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;IILnet/minecraft/resources/Identifier;Z)V"))
    private void txmods$lockTooltipPosition(GuiGraphicsExtractor graphics, Font font, List<Component> text, Optional<TooltipComponent> data, int x, int y, Identifier backgroundTexture, boolean extraSpaceAfterFirstLine) {
        boolean lockable = data.orElse(null) instanceof ShulkerBoxPreview.TooltipData;

        if (ShulkerBoxPreview.isLockKeyPressed() && lockable) {
            if (this.txmods$lockedSlot == null && this.hoveredSlot != null) {
                this.txmods$lockedSlot = this.hoveredSlot;
                this.txmods$lockedX = x;
                this.txmods$lockedY = y;
            }
        } else {
            this.txmods$lockedSlot = null;
        }

        if (this.txmods$lockedSlot != null) {
            x = this.txmods$lockedX;
            y = this.txmods$lockedY;
        }

        graphics.setTooltipForNextFrame(font, text, data, x, y, backgroundTexture, extraSpaceAfterFirstLine);
    }
}
