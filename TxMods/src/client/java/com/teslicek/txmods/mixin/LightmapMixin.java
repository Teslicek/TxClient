package com.teslicek.txmods.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.teslicek.txmods.TxFullbrightClient;
import com.teslicek.txmods.TxModsConfig;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Lightmap.class)
public class LightmapMixin {

    @Shadow
    @Final
    private GpuTexture texture;

    @Inject(at = @At("HEAD"), method = "render", cancellable = true)
    private void txmods$disableLightUpdate(LightmapRenderState renderState, CallbackInfo info) {
        if (!TxModsConfig.fullbright())
            return;

        if (TxFullbrightClient.consumeRefillRequest())
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(this.texture, new Vector4f(1.0F, 1.0F, 1.0F, 1.0F));

        info.cancel();
    }
}
