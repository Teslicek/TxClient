package com.teslicek.txmods.mixin;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.teslicek.txmods.enderpearl.EnderPearlTrajectoryPreview;

@Mixin(value = DebugRenderer.class, priority = 520)
public class DebugRendererEnderPearlPreviewMixin {

    private static final int   LANDING_STROKE_ARGB = 0xFF44FF88;
    private static final int   LANDING_FILL_ARGB   = 0x5544FF88;
    private static final float OUTER_RING_RADIUS   = 0.55F;
    private static final float INNER_RING_RADIUS   = 0.22F;
    private static final float RING_STROKE_WIDTH   = 3.5F;
    private static final float CENTER_DOT_SIZE     = 5.0F;
    private static final double NEAR_SKIP_FRUSTUM  = 7.0;

    @Shadow
    @Final
    private List<DebugRenderer.SimpleDebugRenderer> renderers;

    @Inject(method = "emitGizmos", at = @At("HEAD"))
    private void txmods$enderPearlLandingHead(Frustum frustum, double cameraX, double cameraY, double cameraZ,
            float partialTicks, CallbackInfo ci) {

        if (!this.renderers.isEmpty())
            return;

        txmods$drawPearlLandingTarget(frustum, partialTicks);
    }

    @Inject(method = "emitGizmos", at = @At("TAIL"))
    private void txmods$enderPearlLandingTail(Frustum frustum, double cameraX, double cameraY, double cameraZ,
            float partialTicks, CallbackInfo ci) {

        if (this.renderers.isEmpty())
            return;

        txmods$drawPearlLandingTarget(frustum, partialTicks);
    }

    private static void txmods$drawPearlLandingTarget(Frustum frustum, float partialTicks) {
        Minecraft mc = Minecraft.getInstance();

        if (!EnderPearlTrajectoryPreview.shouldDraw(mc))
            return;

        Vec3 landing = EnderPearlTrajectoryPreview.predictLandingPosition(mc.level, mc.player, partialTicks);

        if (landing == null)
            return;

        Vec3 anchor = mc.player.getEyePosition(partialTicks);

        if (!txmods$landingMayBeVisible(frustum, landing, anchor))
            return;

        Vec3 onGround = new Vec3(landing.x, landing.y + 0.02, landing.z);

        GizmoStyle outerRing = GizmoStyle.strokeAndFill(LANDING_STROKE_ARGB, RING_STROKE_WIDTH, LANDING_FILL_ARGB);
        GizmoStyle innerRing = GizmoStyle.stroke(LANDING_STROKE_ARGB, RING_STROKE_WIDTH * 0.85F);

        Gizmos.circle(onGround, OUTER_RING_RADIUS, outerRing).setAlwaysOnTop();
        Gizmos.circle(onGround, INNER_RING_RADIUS, innerRing).setAlwaysOnTop();
        Gizmos.point(onGround, LANDING_STROKE_ARGB, CENTER_DOT_SIZE).setAlwaysOnTop();
    }

    private static boolean txmods$landingMayBeVisible(Frustum frustum, Vec3 landing, Vec3 anchor) {
        double near2 = NEAR_SKIP_FRUSTUM * NEAR_SKIP_FRUSTUM;

        if (landing.distanceToSqr(anchor) < near2)
            return true;

        AABB box = new AABB(landing, landing).inflate(OUTER_RING_RADIUS + 0.35);

        return frustum.isVisible(box);
    }
}
