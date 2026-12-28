package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import net.minecraft.client.gui.components.Tooltip;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Tooltip.class)
public abstract class TooltipClassicMenusMixin {

    @ModifyExpressionValue(method = "createForItem(Ljava/util/List;Lnet/minecraft/network/chat/Component;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/client/gui/components/Tooltip;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/component/TooltipDisplay;splitLines()Z"))
    private static boolean txmods$unwrappedItemTooltip(boolean splitLines) {
        return splitLines && !TxModsConfig.enabled(Tweak.CLASSIC_MENUS);
    }
}
