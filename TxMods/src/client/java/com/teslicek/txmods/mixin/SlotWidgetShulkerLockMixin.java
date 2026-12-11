package com.teslicek.txmods.mixin;

import com.teslicek.txmods.shulkerbox.ShulkerLockScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(SlotWidget.class)
public abstract class SlotWidgetShulkerLockMixin extends AbstractWidget {

    @Shadow
    @Final
    private Slot slot;

    @Shadow
    @Final
    protected Minecraft minecraft;

    protected SlotWidgetShulkerLockMixin(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    @Override
    public boolean isHovered() {
        if (!(this.minecraft.gui.screen() instanceof ShulkerLockScreen screen) || screen.txmods$lockedSlot() == null)
            return super.isHovered();

        return screen.txmods$lockedSlot() == this.slot;
    }
}
