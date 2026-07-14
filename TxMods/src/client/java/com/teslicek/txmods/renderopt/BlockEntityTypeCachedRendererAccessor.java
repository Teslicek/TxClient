package com.teslicek.txmods.renderopt;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import org.jetbrains.annotations.Nullable;

public interface BlockEntityTypeCachedRendererAccessor {

    @Nullable
    BlockEntityRenderer<?, ?> txmods$cachedBer();

    void txmods$assignBer(BlockEntityRenderer<?, ?> renderer);
}
