package com.teslicek.txmods.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.blockoutline.BlockOutlines;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpriteContents.class)
public abstract class SpriteContentsOutlineMixin {

    @Shadow
    @Final
    private Identifier name;

    @Shadow
    @Final
    private int width;

    @Shadow
    @Final
    private int height;

    @Shadow
    @Final
    private NativeImage originalImage;

    @Inject(
        method = "<init>(Lnet/minecraft/resources/Identifier;Lnet/minecraft/client/resources/metadata/animation/FrameSize;Lcom/mojang/blaze3d/platform/NativeImage;Ljava/util/Optional;Ljava/util/List;Ljava/util/Optional;)V",
        at = @At("TAIL")
    )
    private void txmods$outlineBlockSprite(CallbackInfo ci) {
        TxModsConfig.load();

        if (!BlockOutlines.shouldOutline(this.name))
            return;

        BlockOutlines.apply(this.originalImage, this.width, this.height);
    }
}
