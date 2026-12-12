package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.PickupParticleStates;
import com.teslicek.txoptimizations.RenderStateBuffers;
import net.minecraft.client.particle.ItemPickupParticle;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemPickupParticle.class)
public abstract class ItemPickupParticleMixin implements PickupParticleStates {

    @Shadow
    @Final
    protected EntityRenderState itemRenderState;

    @Unique
    private @Nullable EntityRenderState txoptimizations$otherState;

    @Override
    public void txoptimizations$setOtherState(EntityRenderState state) {
        this.txoptimizations$otherState = state;
    }

    @Override
    public EntityRenderState txoptimizations$frameState() {
        if (RenderStateBuffers.parity() == 0)
            return this.itemRenderState;

        if (this.txoptimizations$otherState == null)
            throw new IllegalStateException("An item pickup particle was created without its second render state");

        return this.txoptimizations$otherState;
    }
}
