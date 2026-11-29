package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyMapping.class)
public abstract class AlwaysSprintClientMixin {

    @ModifyReturnValue(method = "isDown", at = @At("RETURN"))
    private boolean txmods$forceSprintHeld(boolean original) {
        if (!TxModsConfig.enabled(Tweak.ALWAYS_SPRINT))
            return original;

        Minecraft mc = Minecraft.getInstance();

        if (mc == null)
            return original;

        if (mc.options == null)
            return original;

        if ((Object) this != mc.options.keySprint)
            return original;

        return true;
    }
}
