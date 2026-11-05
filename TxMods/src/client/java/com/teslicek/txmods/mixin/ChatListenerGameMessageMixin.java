package com.teslicek.txmods.mixin;

import com.teslicek.txmods.ClientEvents;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatListener.class)
public abstract class ChatListenerGameMessageMixin {

    @Inject(method = "handleSystemMessage", at = @At("HEAD"))
    private void txmods$gameMessage(Component message, boolean overlay, CallbackInfo info) {
        ClientEvents.gameMessage(message, overlay);
    }
}
