package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.vertex.PoseStack;
import com.teslicek.txoptimizations.AvatarModelLookup;
import com.teslicek.txoptimizations.AvatarSkins;
import com.teslicek.txoptimizations.ModelCopies;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.entity.ClientMannequin;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {

    @Unique
    private volatile AvatarModelLookup txoptimizations$firstLookup;

    @Unique
    private volatile AvatarModelLookup txoptimizations$secondLookup;

    @Redirect(method = "getAvatarRenderer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/ClientAvatarEntity;getSkin()Lnet/minecraft/world/entity/player/PlayerSkin;"))
    private PlayerSkin txoptimizations$reuseFrameSkin(ClientAvatarEntity avatar) {
        return AvatarSkins.frameSkin(avatar);
    }

    @Redirect(method = "getAvatarRenderer", at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"), require = 1)
    private Object txoptimizations$rendererForModel(Map<?, ?> renderers, Object model) {
        AvatarModelLookup first = this.txoptimizations$firstLookup;

        if (first != null && first.source() == renderers)
            return first.renderer((PlayerModelType) model);

        AvatarModelLookup second = this.txoptimizations$secondLookup;

        if (second != null && second.source() == renderers)
            return second.renderer((PlayerModelType) model);

        AvatarModelLookup lookup = AvatarModelLookup.of(renderers);

        this.txoptimizations$secondLookup = first;
        this.txoptimizations$firstLookup  = lookup;

        return lookup.renderer((PlayerModelType) model);
    }

    @Shadow
    private Map<EntityType<?>, EntityRenderer<?, ?>> renderers;

    @Shadow
    private Map<PlayerModelType, AvatarRenderer<AbstractClientPlayer>> playerRenderers;

    @Shadow
    private Map<PlayerModelType, AvatarRenderer<ClientMannequin>> mannequinRenderers;

    @Inject(method = "onResourceManagerReload", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderers;createEntityRenderers(Lnet/minecraft/client/renderer/entity/EntityRendererProvider$Context;)Ljava/util/Map;"), require = 1)
    private void txoptimizations$buildCopies(ResourceManager resourceManager, CallbackInfo ci, @Local EntityRendererProvider.Context context, @Share("copies") LocalRef<CompletableFuture<?>> copies) {
        copies.set(ModelCopies.build(() -> List.of(EntityRenderers.createEntityRenderers(context), EntityRenderers.<AbstractClientPlayer>createAvatarRenderers(context), EntityRenderers.<ClientMannequin>createAvatarRenderers(context))));
    }

    @Inject(method = "onResourceManagerReload", at = @At("TAIL"))
    private void txoptimizations$copyModels(ResourceManager resourceManager, CallbackInfo ci, @Share("copies") LocalRef<CompletableFuture<?>> copies) {
        ModelCopies.replace(ModelCopies.Source.ENTITIES, List.of(this.renderers, this.playerRenderers, this.mannequinRenderers), copies.get());
    }

    @Redirect(method = "submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lnet/minecraft/client/renderer/state/level/CameraRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V", ordinal = 2), require = 1)
    private void txoptimizations$skipTranslateBeforePop(PoseStack poseStack, double x, double y, double z) {
    }
}
