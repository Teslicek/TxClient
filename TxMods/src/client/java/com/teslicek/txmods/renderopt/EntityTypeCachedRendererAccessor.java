package com.teslicek.txmods.renderopt;

import net.minecraft.client.renderer.entity.EntityRenderer;
import org.jetbrains.annotations.Nullable;

public interface EntityTypeCachedRendererAccessor {

    @Nullable
    EntityRenderer<?, ?> txmods$cachedEntityRenderer();

    void txmods$assignEntityRenderer(EntityRenderer<?, ?> renderer);
}
