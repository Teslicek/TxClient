package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.ProfileCommands;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.commands.SuggestionBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerImplCommandsMixin {

    @Shadow
    protected SuggestionBox commandSuggestions;

    @Inject(method = "handleCommands", at = @At("RETURN"))
    private void txoptimizations$suggestProfileCommands(CallbackInfo ci) {
        ProfileCommands.addSuggestions(((CommandBoxAccessor) this.commandSuggestions).txoptimizations$dispatcher());
    }
}
