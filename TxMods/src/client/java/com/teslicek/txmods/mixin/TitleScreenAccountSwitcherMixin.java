package com.teslicek.txmods.mixin;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.account.TitleScreenAccountIcon;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public class TitleScreenAccountSwitcherMixin {

    @Inject(method = "init", at = @At("TAIL"))
    private void txmods$addAccountSwitcherIcon(CallbackInfo ci) {
        if (!TxModsConfig.enabled(Tweak.ACCOUNT_SWITCHER))
            return;

        TitleScreenAccountIcon.addToIconRow((TitleScreen) (Object) this);
    }
}
