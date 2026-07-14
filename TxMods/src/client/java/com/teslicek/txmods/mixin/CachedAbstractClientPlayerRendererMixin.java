package com.teslicek.txmods.mixin;

import com.teslicek.txmods.renderopt.PlayerWideSlimRendererHolder;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(AbstractClientPlayer.class)
public abstract class CachedAbstractClientPlayerRendererMixin extends CachedEntityDispatcherLookupMixin {

    @Shadow
    public abstract PlayerSkin getSkin();

    @Override
    public EntityRenderer<?, ?> txmods$dispatcherRendererFromCache() {
        @Nullable EntityRenderer<?, ?> slimWide = PlayerWideSlimRendererHolder.forModel(this.getSkin().model());

        if (slimWide != null)
            return slimWide;

        return super.txmods$dispatcherRendererFromCache();
    }
}
