package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.PickupParticleStates;
import net.minecraft.client.particle.ItemPickupParticle;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.client.particle.ItemPickupParticleGroup$ParticleInstance")
public abstract class ItemPickupParticleInstanceMixin {

    @Redirect(method = "fromParticle", at = @At(value = "FIELD", target = "Lnet/minecraft/client/particle/ItemPickupParticle;itemRenderState:Lnet/minecraft/client/renderer/entity/state/EntityRenderState;", opcode = Opcodes.GETFIELD), require = 1)
    private static EntityRenderState txoptimizations$frameState(ItemPickupParticle particle) {
        return ((PickupParticleStates) particle).txoptimizations$frameState();
    }
}
