package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.modlist.ModListButtons;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TitleScreen.class)
public class TitleScreenModListMixin {

    @Inject(method = "createNormalMenuOptions", at = @At("RETURN"))
    private void txmods$addModsButton(int topPos, int spacing, CallbackInfoReturnable<Integer> cir) {
        if (TxModsConfig.enabled(Tweak.MOD_LIST))
            ModListButtons.addTitleButton((TitleScreen) (Object) this, cir.getReturnValue());
    }

    @ModifyArg(method = "init", at = @At(value = "INVOKE", target = "Lcom/mojang/realmsclient/gui/screens/RealmsNotificationsScreen;init(II)V"), index = 1)
    private int txmods$hideRealmsNotifications(int height) {
        return TxModsConfig.enabled(Tweak.MOD_LIST) ? ModListButtons.HIDDEN_REALMS_NOTIFICATIONS : height;
    }

    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/language/I18n;get(Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;"))
    private String txmods$showModCount(String key, Object[] args, Operation<String> original) {
        if (TxModsConfig.enabled(Tweak.MOD_LIST) && key.equals("menu.modded"))
            return ModListButtons.titleModCount();

        return original.call(key, args);
    }
}
