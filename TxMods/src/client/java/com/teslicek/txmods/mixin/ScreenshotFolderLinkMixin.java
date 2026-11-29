package com.teslicek.txmods.mixin;

import com.teslicek.txmods.screenshot.ScreenshotFolder;
import java.util.function.Consumer;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Screenshot.class)
public abstract class ScreenshotFolderLinkMixin {

    @ModifyArg(method = "grab(Lnet/minecraft/client/Minecraft;Z)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Screenshot;grab(Ljava/io/File;Lcom/mojang/blaze3d/pipeline/RenderTarget;Ljava/util/function/Consumer;)V"), index = 2)
    private static Consumer<Component> txmods$addFolderLink(Consumer<Component> chat) {
        return message -> chat.accept(ScreenshotFolder.withLink(message));
    }
}
