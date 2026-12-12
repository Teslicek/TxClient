package com.teslicek.txoptimizations;

import net.minecraft.client.renderer.entity.state.EntityRenderState;

public interface PickupParticleStates {

    void txoptimizations$setOtherState(EntityRenderState state);

    EntityRenderState txoptimizations$frameState();
}
