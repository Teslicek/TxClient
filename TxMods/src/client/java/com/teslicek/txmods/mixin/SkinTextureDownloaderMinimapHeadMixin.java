package com.teslicek.txmods.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.teslicek.txmods.MinimapHeads;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.core.ClientAsset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SkinTextureDownloader.class)
public abstract class SkinTextureDownloaderMinimapHeadMixin {

    @Inject(method = "registerTextureInManager", at = @At("HEAD"))
    private void txmods$keepMinimapHead(ClientAsset.Texture texture, NativeImage contents, CallbackInfoReturnable<CompletableFuture<ClientAsset.Texture>> info) {
        MinimapHeads.keepDownloadedHead(texture.texturePath(), contents);
    }
}
