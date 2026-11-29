package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.teslicek.txoptimizations.ParallelFeatures;
import com.teslicek.txoptimizations.RenderThreadStack;
import com.teslicek.txoptimizations.RenderWorker;
import com.teslicek.txoptimizations.TextureManagerVersion;
import com.teslicek.txoptimizations.WorkerTextureLoads;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.renderer.texture.AbstractTexture;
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
public abstract class TextureManagerMixin implements TextureManagerVersion {

    @Shadow
    @Final
    private Map<Identifier, AbstractTexture> byPath;

    @WrapMethod(method = "getTexture(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/texture/AbstractTexture;")
    private AbstractTexture txoptimizations$locked(Identifier location, Operation<AbstractTexture> original) {
        if (WorkerTextureLoads.isServing())
            return original.call(location);

        if (!ParallelFeatures.lock())
            return this.txoptimizations$loadedOrAwait(location, original);

        try {
            boolean loaded = this.byPath.containsKey(location);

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
    private AbstractTexture txoptimizations$loadedOrAwait(Identifier location, Operation<AbstractTexture> original) {
        AbstractTexture texture = this.byPath.get(location);

        if (texture != null)
            return texture;

        RenderWorker.awaitFromMain();

        return original.call(location);
    }

    @Unique
    private int txoptimizations$version;

    @Inject(method = {"register", "release", "close"}, at = @At("HEAD"))
    private void txoptimizations$changeTextures(CallbackInfo ci) {
        RenderWorker.awaitFromMain();
        this.txoptimizations$version ++;
    }

    @Inject(method = "dumpAllSheets", at = @At("HEAD"))
    private void txoptimizations$awaitBeforeDump(CallbackInfo ci) {
        RenderWorker.awaitFromMain();
    }

    @Inject(method = "reload", at = @At("HEAD"))
    private void txoptimizations$awaitBeforeReload(CallbackInfoReturnable<CompletableFuture<Void>> cir) {
        RenderWorker.awaitFromMain();
    }

    @Override
    public int txoptimizations$getVersion() {
        return this.txoptimizations$version;
    }
}
