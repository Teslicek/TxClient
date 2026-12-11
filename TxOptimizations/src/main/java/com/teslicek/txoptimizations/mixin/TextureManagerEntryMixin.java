package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.TextureEntry;
import com.teslicek.txoptimizations.TextureVersion;
import net.minecraft.client.renderer.texture.TextureHandle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.renderer.texture.TextureManager$Entry")
public abstract class TextureManagerEntryMixin implements TextureEntry {

    @Shadow
    private TextureHandle current;

    @Inject(method = "finishReload", at = @At("HEAD"))
    private void txoptimizations$changeTexture(CallbackInfo ci) {
        TextureVersion.change();
    }

    @Override
    public TextureHandle txoptimizations$current() {
        return this.current;
    }
}
