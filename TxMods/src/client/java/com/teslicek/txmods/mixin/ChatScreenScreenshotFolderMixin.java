package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teslicek.txmods.screenshot.ScreenshotFolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChatScreen.class)
public abstract class ChatScreenScreenshotFolderMixin {

    @WrapOperation(method = "handleComponentClicked", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/ChatScreen;defaultHandleGameClickEvent(Lnet/minecraft/network/chat/ClickEvent;Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/screens/Screen;)V"))
    private void txmods$showScreenshotInFolder(ClickEvent event, Minecraft minecraft, Screen screen, Operation<Void> original) {
        if (event instanceof ClickEvent.Custom link && link.id().equals(ScreenshotFolder.LINK)) {
            ScreenshotFolder.show(link);
            return;
        }

        original.call(event, minecraft, screen);
    }
}
