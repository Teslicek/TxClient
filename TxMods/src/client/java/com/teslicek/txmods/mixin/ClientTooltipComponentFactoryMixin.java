package com.teslicek.txmods.mixin;

import com.teslicek.txmods.ClientEvents;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientTooltipComponent.class)
public interface ClientTooltipComponentFactoryMixin {

    @Inject(method = "create(Lnet/minecraft/world/inventory/tooltip/TooltipComponent;)Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipComponent;", at = @At("HEAD"), cancellable = true)
    private static void txmods$modTooltip(TooltipComponent data, CallbackInfoReturnable<ClientTooltipComponent> info) {
        ClientTooltipComponent component = ClientEvents.tooltip(data);

        if (component != null)
            info.setReturnValue(component);
    }
}
