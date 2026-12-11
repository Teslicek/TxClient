package com.teslicek.txmods.mixin;

import com.teslicek.txmods.shulkerbox.ShulkerBoxPreview;
import com.teslicek.txmods.shulkerbox.ShulkerLockScreen;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenShulkerLockMixin implements ShulkerLockScreen {

    @Shadow
    @Final
    protected AbstractContainerMenu menu;

    @Shadow
    @Final
    private List<SlotGroup> slotGroups;

    @Unique
    @Nullable
    private Slot txmods$lockedSlot = null;

    @Unique
    private int txmods$lockedX = 0;

    @Unique
    private int txmods$lockedY = 0;

    @Shadow
    protected abstract @Nullable SlotWidget getHoveredSlot();

    @Inject(method = "getHoveredSlot", at = @At("HEAD"), cancellable = true)
    private void txmods$forceFocusLockedSlot(CallbackInfoReturnable<SlotWidget> cir) {
        Slot locked = this.txmods$lockedSlot;

        if (locked == null)
            return;

        if (!locked.hasItem() || !this.menu.slots.contains(locked) || !this.menu.getCarried().isEmpty()) {
            this.txmods$lockedSlot = null;
            return;
        }

        cir.setReturnValue(locked.isActive() ? this.txmods$widget(locked) : null);
    }

    @Inject(method = "extractSlots", at = @At("HEAD"))
    private void txmods$lockTooltipPosition(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        SlotWidget hovered = this.getHoveredSlot();

        if (hovered == null || !hovered.slot().hasItem() || !this.menu.getCarried().isEmpty())
            return;

        boolean lockable = hovered.slot().getItem().getTooltipImage().orElse(null) instanceof ShulkerBoxPreview.TooltipData;

        if (!ShulkerBoxPreview.isLockKeyPressed() || !lockable) {
            this.txmods$lockedSlot = null;
            return;
        }

        if (this.txmods$lockedSlot != null)
            return;

        this.txmods$lockedSlot = hovered.slot();
        this.txmods$lockedX    = graphics.mouseX();
        this.txmods$lockedY    = graphics.mouseY();
    }

    @Override
    public @Nullable Slot txmods$lockedSlot() {
        return this.txmods$lockedSlot;
    }

    @Override
    public int txmods$lockedX() {
        return this.txmods$lockedX;
    }

    @Override
    public int txmods$lockedY() {
        return this.txmods$lockedY;
    }

    @Unique
    private SlotWidget txmods$widget(Slot slot) {
        for (SlotGroup group : this.slotGroups) {
            for (SlotWidget widget : group.children()) {
                if (widget.slot() == slot)
                    return widget;
            }
        }

        throw new IllegalStateException("The locked shulker box slot " + slot.index + " has no slot widget on " + this.getClass().getName());
    }
}
