package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.SkinAlpha;
import net.minecraft.client.renderer.texture.TextureResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureResources.class)
public abstract class TextureResourcesSkinAlphaMixin {

    @Inject(method = "close", at = @At("HEAD"))
    private void txoptimizations$forgetSkinAlpha(CallbackInfo ci) {
        SkinAlpha.forget(((TextureResources) (Object) this).textureView());
    }
}
