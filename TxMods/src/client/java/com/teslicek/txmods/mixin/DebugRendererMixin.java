package com.teslicek.txmods.mixin;

import com.teslicek.txmods.enderpearl.EnderPearlTrajectoryPreview;
import com.teslicek.txmods.oreesp.OreESP;
import com.teslicek.txmods.tnt.TntHologram;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugRenderer.class)
public class DebugRendererMixin {

    @Unique
    private static final int   MELEE_TARGET_ARGB   = 0xFFFF0000;
    @Unique
    private static final int   LANDING_STROKE_ARGB = 0xFF44FF88;
    @Unique
    private static final int   LANDING_FILL_ARGB   = 0x5544FF88;
    @Unique
    private static final float OUTER_RING_RADIUS   = 0.55F;
    @Unique
    private static final float INNER_RING_RADIUS   = 0.22F;
    @Unique
    private static final float RING_STROKE_WIDTH   = 3.5F;
    @Unique
    private static final float CENTER_DOT_SIZE     = 5.0F;
    @Unique
    private static final double NEAR_SKIP_FRUSTUM  = 7.0;

    @Shadow
    @Final
    private List<DebugRenderer.SimpleDebugRenderer> renderers;

    @Inject(method = "emitGizmos", at = @At("HEAD"), cancellable = true)
    private void txmods$addonsWhenVanillaAbsent(Frustum frustum, double cameraX, double cameraY, double cameraZ,
            float partialTicks, CallbackInfo ci) {

        if (!this.renderers.isEmpty())
            return;

        this.txmods$emitAddons(frustum, partialTicks);
        ci.cancel();
    }

    @Inject(method = "emitGizmos", at = @At("TAIL"))
    private void txmods$addonsAfterVanilla(Frustum frustum, double cameraX, double cameraY, double cameraZ,
            float partialTicks, CallbackInfo ci) {

        if (this.renderers.isEmpty())
            return;

        this.txmods$emitAddons(frustum, partialTicks);
    }

    @Unique
    private void txmods$emitAddons(Frustum frustum, float partialTicks) {
        txmods$drawInvisiblePlayers(frustum, partialTicks);
        txmods$drawMeleeCrosshairPlayer(frustum, partialTicks);
        txmods$drawPearlLanding(frustum, partialTicks);
        TntHologram.emit(frustum, partialTicks);

        if (OreESP.isHeld())
            txmods$drawOreEsp(frustum);
    }

    @Unique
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
            Vec3 delta  = lerped.subtract(entity.position());

            Gizmos.cuboid(entity.getBoundingBox().move(delta), GizmoStyle.stroke(MELEE_TARGET_ARGB));
        }
    }

    @Unique
    private static void txmods$drawOreEsp(Frustum frustum) {
        for (OreESP.Edge edge : OreESP.getCache()) {
            if (!frustum.isVisible(edge.bounds()))
                continue;

            Gizmos.line(edge.from(), edge.to(), edge.argb()).setAlwaysOnTop();
        }
    }

    @Unique
    private static void txmods$drawMeleeCrosshairPlayer(Frustum frustum, float partialTicks) {
        Minecraft client = Minecraft.getInstance();

        if (!txmods$wouldMeleeCrosshairTargetPlayer(client))
            return;

        HitResult hitResult = client.hitResult;

        if (!(hitResult instanceof EntityHitResult entityHit))
            return;

        Entity target = entityHit.getEntity();

        if (!(target instanceof Player))
            return;

        if (!frustum.isVisible(target.getBoundingBox()))
            return;

        Vec3 lerped = target.getPosition(partialTicks);
        Vec3 delta  = lerped.subtract(target.position());

        Gizmos.cuboid(target.getBoundingBox().move(delta), GizmoStyle.stroke(MELEE_TARGET_ARGB));
    }

    @Unique
    private static boolean txmods$wouldMeleeCrosshairTargetPlayer(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.hitResult == null)
            return false;

        if (mc.gameMode == null)
            return false;

        if (mc.gameMode.isSpectator())
            return false;

        if (mc.player.isHandsBusy())
            return false;

        if (mc.hitResult.getType() != HitResult.Type.ENTITY)
            return false;

        EntityHitResult entityHit = (EntityHitResult) mc.hitResult;
        Entity          target    = entityHit.getEntity();

        if (!(target instanceof Player))
            return false;

        if (target == mc.player)
            return false;

        ItemStack heldItem = mc.player.getItemInHand(InteractionHand.MAIN_HAND);

        if (!heldItem.isItemEnabled(mc.level.enabledFeatures()))
            return false;

        if (mc.player.cannotAttackWithItem(heldItem, 0))
            return false;

        if (heldItem.get(DataComponents.PIERCING_WEAPON) != null)
            return false;

        AttackRange customItemRange = heldItem.get(DataComponents.ATTACK_RANGE);

        if (customItemRange != null && !customItemRange.isInRange(mc.player, mc.hitResult.getLocation()))
            return false;

        return true;
    }

    @Unique
    private static void txmods$drawPearlLanding(Frustum frustum, float partialTicks) {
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

    @Unique
    private static boolean txmods$landingMayBeVisible(Frustum frustum, Vec3 landing, Vec3 anchor) {
        double near2 = NEAR_SKIP_FRUSTUM * NEAR_SKIP_FRUSTUM;

        if (landing.distanceToSqr(anchor) < near2)
            return true;

        AABB box = new AABB(landing, landing).inflate(OUTER_RING_RADIUS + 0.35);

        return frustum.isVisible(box);
    }
}
