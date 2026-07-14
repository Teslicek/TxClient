package com.teslicek.txmods.mixin;

import com.teslicek.txmods.oreesp.OreESP;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugRenderer.class)
public class DebugRendererOptimizationMixin {

    @Shadow
    @Final
    private List<DebugRenderer.SimpleDebugRenderer> renderers;

    @Inject(method = "emitGizmos", at = @At("HEAD"), cancellable = true)
    private void txmods$noopVanillaLayersWhenAbsent(Frustum frustum, double cameraX, double cameraY, double cameraZ,
            float partialTicks, CallbackInfo ci) {

        if (!this.renderers.isEmpty())
            return;

        this.txmods$emitAddonGizmos(frustum, partialTicks);
        ci.cancel();
    }

    @Inject(method = "emitGizmos", at = @At("TAIL"))
    private void txmods$addonsAfterVanilla(Frustum frustum, double cameraX, double cameraY, double cameraZ,
            float partialTicks, CallbackInfo ci) {

        if (this.renderers.isEmpty())
            return;

        this.txmods$emitAddonGizmos(frustum, partialTicks);
    }

    private void txmods$emitAddonGizmos(Frustum frustum, float partialTicks) {
        txmods$drawInvisiblePlayers(frustum, partialTicks);

        if (OreESP.isHeld())
            txmods$drawOreEsp(frustum);
    }

    private static void txmods$drawInvisiblePlayers(Frustum frustum, float partialTicks) {
        Minecraft client = Minecraft.getInstance();

        if (client.level == null)
            return;

        for (Entity entity : client.level.entitiesForRendering()) {

            if (entity == client.player)
                continue;

            if (!(entity instanceof Player player))
                continue;

            if (player.isSpectator())
                continue;

            if (!entity.isInvisible())
                continue;

            if (!frustum.isVisible(entity.getBoundingBox()))
                continue;

            Vec3 lerped = entity.getPosition(partialTicks);
            Vec3 delta = lerped.subtract(entity.position());

            Gizmos.cuboid(entity.getBoundingBox().move(delta), GizmoStyle.stroke(0xFFFF0000));
        }
    }

    private static void txmods$drawOreEsp(Frustum frustum) {

        for (OreESP.Edge edge : OreESP.getCache()) {
            if (!frustum.isVisible(edge.bounds()))
                continue;

            Gizmos.line(edge.from(), edge.to(), edge.argb()).setAlwaysOnTop();
        }
    }
}
