package com.teslicek.txmods.mixin;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.weapon.WeaponMeleeTooltipPostProcessor;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Screen.class)
public class ScreenMeleeWeaponTooltipMixin {

    @Inject(method = "getTooltipFromItem", at = @At("RETURN"), cancellable = true)
    private static void txmods$patchMeleeItemTooltipLines(
        Minecraft minecraft,
        ItemStack itemStack,
        CallbackInfoReturnable<List<Component>> cir
    ) {
        if (!TxModsConfig.enabled(Tweak.MELEE_TOOLTIP))
            return;

        cir.setReturnValue(WeaponMeleeTooltipPostProcessor.process(itemStack, minecraft.player, cir.getReturnValue()));
    }
}
