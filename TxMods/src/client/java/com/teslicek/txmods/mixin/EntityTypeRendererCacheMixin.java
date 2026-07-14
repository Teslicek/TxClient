package com.teslicek.txmods.mixin;

import com.teslicek.txmods.renderopt.EntityTypeCachedRendererAccessor;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EntityType.class)
public class EntityTypeRendererCacheMixin implements EntityTypeCachedRendererAccessor {

    private @Nullable EntityRenderer<?, ?> txmods$cachedEntityRendererInstance;

    @Override
    public @Nullable EntityRenderer<?, ?> txmods$cachedEntityRenderer() {
        return this.txmods$cachedEntityRendererInstance;
    }

    @Override
    public void txmods$assignEntityRenderer(EntityRenderer<?, ?> renderer) {
        this.txmods$cachedEntityRendererInstance = renderer;
    }
}
