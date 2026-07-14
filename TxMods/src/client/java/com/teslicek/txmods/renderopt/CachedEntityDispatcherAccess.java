package com.teslicek.txmods.renderopt;

import net.minecraft.client.renderer.entity.EntityRenderer;

public interface CachedEntityDispatcherAccess {

    EntityRenderer<?, ?> txmods$dispatcherRendererFromCache();

    default void txmods$entityDataUnpack(int serializedId) {

    }
}
