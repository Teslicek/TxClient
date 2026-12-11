package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.NativeImage;
import com.teslicek.txoptimizations.SkinAlpha;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.client.renderer.texture.TextureResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SkinTextureDownloader.class)
public abstract class SkinTextureDownloaderAlphaMixin {

    @ModifyExpressionValue(method = "lambda$registerTextureInManager$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/TextureResources;from2dImage(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/platform/NativeImage;)Lnet/minecraft/client/renderer/texture/TextureResources;"), require = 1)
    private TextureResources txoptimizations$rememberSkinAlpha(TextureResources texture, @Local(argsOnly = true) NativeImage contents) {
        SkinAlpha.register(texture.textureView(), contents);

        return texture;
    }
}
