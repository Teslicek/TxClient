package com.teslicek.txmods.mixin;

import java.util.Map;
import java.util.Queue;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TrackingEmitter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
public class ParticleEngineEmptyRenderMixin {

    @Shadow
    @Final
    private Map<ParticleRenderType, ParticleGroup<?>> particles;

    @Shadow
    @Final
    private Queue<TrackingEmitter> trackingEmitters;

    @Shadow
    @Final
    private Queue<Particle> particlesToAdd;

    @Inject(method = "extract", at = @At("HEAD"), cancellable = true)
    private void txmods$skipEmptyParticleExtract(ParticlesRenderState particlesRenderState, Frustum frustum,
            Camera camera, float partialTick, CallbackInfo ci) {

        if (this.particles.isEmpty() && this.trackingEmitters.isEmpty() && this.particlesToAdd.isEmpty())
            ci.cancel();
    }
}
