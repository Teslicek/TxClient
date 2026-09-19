package com.teslicek.txmods.mixin;

import com.teslicek.txmods.freecam.Freecam;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Inventory.class)
public abstract class FreecamInventorySlotMixin {

    @Inject(method = "setSelectedSlot", at = @At("HEAD"), cancellable = true)
    private void txmods$blockSlotChangeInFreecam(int selected, CallbackInfo ci) {
        if (Freecam.isActive())
            ci.cancel();
    }
}
