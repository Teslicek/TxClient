package com.teslicek.txoptimizations.mixin;

import com.google.common.collect.ImmutableMap;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.PipelineBuilder;
import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.teslicek.txoptimizations.FadedInTerrain;
import com.teslicek.txoptimizations.GpuCubes;
import com.teslicek.txoptimizations.LazyPipelines;
import com.teslicek.txoptimizations.RgssShortcut;
import com.teslicek.txoptimizations.ShaderIncludesDigest;
import com.teslicek.txoptimizations.SkyFarPlane;
import com.teslicek.txoptimizations.SpirvCache;
import com.teslicek.txoptimizations.WornHats;
import com.teslicek.txoptimizations.hud.HudShaderOverrides;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ShaderManager.class)
public abstract class ShaderManagerMixin {

    @Inject(method = "loadConfigs", at = @At("HEAD"))
    private static void txoptimizations$startIncludes(CallbackInfoReturnable<ShaderManager.Configs> cir) {
        SpirvCache.startIncludes();
        HudShaderOverrides.startLoading();
    }

    @Inject(method = "loadShader", at = @At("HEAD"))
    private static void txoptimizations$collectOverride(Identifier location, Resource resource, ShaderType type, ImmutableMap.Builder<?, String> output, CallbackInfo ci) {
        HudShaderOverrides.collect(location, resource, type);
    }

    @WrapOperation(method = "loadInclude", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/ShaderSource$CachedIncludeSource;create(Lnet/minecraft/resources/Identifier;Ljava/lang/String;)Lcom/mojang/blaze3d/pipeline/ShaderSource$CachedIncludeSource;"))
    private static ShaderSource.CachedIncludeSource txoptimizations$collectInclude(Identifier id, String contents, Operation<ShaderSource.CachedIncludeSource> original) {
        SpirvCache.collectInclude(id, contents);

        return original.call(id, contents);
    }

    @ModifyReturnValue(method = "loadConfigs", at = @At("RETURN"))
    private static ShaderManager.Configs txoptimizations$digestIncludes(ShaderManager.Configs configs) {
        ((ShaderIncludesDigest) (Object) configs).txoptimizations$setIncludesDigest(SpirvCache.finishIncludes());
        HudShaderOverrides.finishLoading();

        return configs;
    }

    @Inject(method = "reload", at = @At("HEAD"))
    private void txoptimizations$rememberLazyPipelines(CallbackInfoReturnable<?> cir) {
        LazyPipelines.remember();
    }

    @WrapOperation(method = "lambda$reload$1", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ShaderManager;compilePipelines(Lcom/mojang/blaze3d/pipeline/PipelineBuilder;Lcom/mojang/blaze3d/pipeline/ShaderSource;Ljava/util/List;Ljava/util/concurrent/Executor;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"), require = 1)
    private static CompletableFuture<List<CompiledRenderPipeline>> txoptimizations$compileLazyPipelines(PipelineBuilder builder, ShaderSource shaders, List<PipelineCache.Key> required, Executor taskExecutor, Executor reloadExecutor, Operation<CompletableFuture<List<CompiledRenderPipeline>>> original) {
        List<PipelineCache.Key>                         lazy     = LazyPipelines.lazy(required, shaders);
        CompletableFuture<List<CompiledRenderPipeline>> compiled = original.call(builder, shaders, lazy, taskExecutor, reloadExecutor);

        return original.call(builder, shaders, required, taskExecutor, reloadExecutor).thenCombine(compiled, (pipelines, lazyPipelines) -> {
            LazyPipelines.compiled(lazy, lazyPipelines);

            return pipelines;
        });
    }

    @Inject(method = "apply", at = @At("RETURN"))
    private void txoptimizations$addLazyPipelines(CallbackInfo ci) {
        LazyPipelines.insert(RenderSystemPipelineCacheAccessor.txoptimizations$currentPipelineCache());
    }

    @ModifyExpressionValue(method = "loadShader", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/Resource;readAllAsString()Ljava/lang/String;"))
    private static String txoptimizations$patchSources(String contents, @Local(argsOnly = true) Identifier location) {
        return GpuCubes.patch(location, WornHats.patch(location, SkyFarPlane.patch(location, FadedInTerrain.patch(location, contents))));
    }

    @ModifyExpressionValue(method = "loadInclude", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/Resource;readAllAsString()Ljava/lang/String;"))
    private static String txoptimizations$patchIncludes(String contents, @Local(argsOnly = true) Identifier location) {
        return RgssShortcut.patch(location, contents);
    }
}
