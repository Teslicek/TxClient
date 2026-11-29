package com.teslicek.txoptimizations.mixin;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(PlayerSkinRenderCache.RenderInfo.class)
public abstract class PlayerSkinRenderInfoMixin {

    @Shadow
    @Final
    private PlayerSkin playerSkin;

    @Overwrite
    public GpuTextureView textureView() {
        return Minecraft.getInstance().getTextureManager().getTexture(this.playerSkin.body().texturePath()).getTextureView();
    }
}
