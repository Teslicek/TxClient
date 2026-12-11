package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.teslicek.txoptimizations.ParallelFeatures;
import com.teslicek.txoptimizations.RenderThreadStack;
import com.teslicek.txoptimizations.RenderWorker;
import com.teslicek.txoptimizations.TextureEntry;
import com.teslicek.txoptimizations.TextureVersion;
import com.teslicek.txoptimizations.WorkerTextureLoads;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TextureManager.class)
public abstract class TextureManagerMixin {

    @Shadow
    @Final
    private Map<Identifier, TextureEntry> byPath;

    @WrapMethod(method = "getTexture(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/texture/TextureHandle;")
    private TextureHandle txoptimizations$locked(Identifier location, Operation<TextureHandle> original) {
        if (WorkerTextureLoads.isServing())
            return original.call(location);

        if (!ParallelFeatures.lock())
            return this.txoptimizations$loadedOrAwait(location, original);

        try {
            boolean loaded = this.txoptimizations$loaded(location) != null;

            if (!loaded && ParallelFeatures.isWorkerThread())
                return WorkerTextureLoads.await((TextureManager) (Object) this, location);

            if (loaded || !RenderThreadStack.isMain())
                return original.call(location);
        } finally {
            ParallelFeatures.unlock();
        }

        RenderWorker.awaitFromMain();

        return original.call(location);
    }

    @Unique
    private TextureHandle txoptimizations$loadedOrAwait(Identifier location, Operation<TextureHandle> original) {
        TextureHandle texture = this.txoptimizations$loaded(location);

        if (texture != null)
            return texture;

        RenderWorker.awaitFromMain();

        return original.call(location);
    }

    @Unique
    private TextureHandle txoptimizations$loaded(Identifier location) {
        TextureEntry entry = this.byPath.get(location);

        return entry == null ? null : entry.txoptimizations$current();
    }

    @Inject(method = {"registerProvider", "release", "close"}, at = @At("HEAD"))
    private void txoptimizations$changeTextures(CallbackInfo ci) {
        TextureVersion.change();
    }

    @Inject(method = "dumpTextures", at = @At("HEAD"))
    private void txoptimizations$awaitBeforeDump(CallbackInfo ci) {
        RenderWorker.awaitFromMain();
    }

    @Inject(method = "reload", at = @At("HEAD"))
    private void txoptimizations$awaitBeforeReload(CallbackInfoReturnable<CompletableFuture<Void>> cir) {
        RenderWorker.awaitFromMain();
    }
}
