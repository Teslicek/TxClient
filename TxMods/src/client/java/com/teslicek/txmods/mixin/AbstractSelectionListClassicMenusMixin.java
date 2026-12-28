package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractSelectionList.class)
public abstract class AbstractSelectionListClassicMenusMixin {

    @ModifyExpressionValue(method = "extractItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/InputType;isMouse()Z"))
    private boolean txmods$outlineOnlySelected(boolean mouse) {
        return mouse && !TxModsConfig.enabled(Tweak.CLASSIC_MENUS);
    }
}
