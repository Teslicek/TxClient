package com.teslicek.txmods.mixin;

import com.teslicek.txmods.renderopt.EntityTypeCachedRendererAccessor;
import com.teslicek.txmods.renderopt.CachedEntityDispatcherAccess;
import com.teslicek.txmods.renderopt.PlayerWideSlimRendererHolder;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.entity.ClientMannequin;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.PlayerModelType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityRenderDispatcher.class, priority = 900)
public abstract class EntityRenderDispatcherCacheMixin {

    @Shadow
    @Final
    private Map<EntityType<?>, EntityRenderer<?, ?>> renderers;

    @Shadow
    @Final
    private Map<PlayerModelType, AvatarRenderer<ClientMannequin>> mannequinRenderers;

    @Overwrite
    @SuppressWarnings("unchecked")
    public <T extends Entity> EntityRenderer<? super T, ?> getRenderer(T entity) {
        CachedEntityDispatcherAccess hook = CachedEntityDispatcherAccess.class.cast(entity);
        EntityRenderer<?, ?> wired = hook.txmods$dispatcherRendererFromCache();

        if (wired != null)
            return (EntityRenderer<? super T, ?>) wired;

        return (EntityRenderer<? super T, ?>) this.txmods$dispatchFallback(entity);
    }

    private EntityRenderer<?, ?> txmods$dispatchFallback(Entity entity) {

        if (entity instanceof ClientMannequin mannequin)
            return this.txmods$mannequinFallback(mannequin);

        return this.renderers.get(entity.getType());
    }

    private AvatarRenderer<ClientMannequin> txmods$mannequinFallback(ClientMannequin mannequin) {
        AvatarRenderer<ClientMannequin> avatar = this.mannequinRenderers.get(mannequin.getSkin().model());

        if (avatar != null)
            return avatar;

        return this.mannequinRenderers.get(PlayerModelType.WIDE);
    }

    @Inject(method = "onResourceManagerReload", at = @At("RETURN"))
    private void txmods$populateTypeRendererCache(ResourceManager resourceManager, CallbackInfo ci) {

        for (Entry<EntityType<?>, EntityRenderer<?, ?>> entry : this.renderers.entrySet())
            EntityTypeCachedRendererAccessor.class.cast(entry.getKey()).txmods$assignEntityRenderer(entry.getValue());

        PlayerWideSlimRendererHolder.WIDE_RENDERER = this.mannequinRenderers.get(PlayerModelType.WIDE);
        PlayerWideSlimRendererHolder.SLIM_RENDERER = this.mannequinRenderers.get(PlayerModelType.SLIM);
    }
}
