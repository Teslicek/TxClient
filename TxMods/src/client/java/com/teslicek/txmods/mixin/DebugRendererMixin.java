package com.teslicek.txmods.mixin;

import com.teslicek.txmods.SpectatedPlayer;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.enderpearl.EnderPearlTrajectoryPreview;
import com.teslicek.txmods.oreesp.OreESP;
import com.teslicek.txmods.tnt.TntHologram;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugRenderer.class)
public class DebugRendererMixin {

    @Unique
    private static final int        MELEE_TARGET_ARGB   = 0xFFFF0000;
    @Unique
    private static final int        LANDING_STROKE_ARGB = 0xFF44FF88;
    @Unique
    private static final int        LANDING_FILL_ARGB   = 0x5544FF88;
    @Unique
    private static final float      OUTER_RING_RADIUS   = 0.55F;
    @Unique
    private static final float      INNER_RING_RADIUS   = 0.22F;
    @Unique
    private static final float      RING_STROKE_WIDTH   = 3.5F;
    @Unique
    private static final float      CENTER_DOT_SIZE     = 5.0F;
    @Unique
    private static final double     NEAR_SKIP_FRUSTUM   = 7.0;
    @Unique
    private static final GizmoStyle PLAYER_OUTLINE      = GizmoStyle.stroke(MELEE_TARGET_ARGB);
    @Unique
    private static final GizmoStyle OUTER_RING          = GizmoStyle.strokeAndFill(LANDING_STROKE_ARGB, RING_STROKE_WIDTH, LANDING_FILL_ARGB);
    @Unique
    private static final GizmoStyle INNER_RING          = GizmoStyle.stroke(LANDING_STROKE_ARGB, RING_STROKE_WIDTH * 0.85F);

    @Inject(method = "emitGizmos", at = @At("TAIL"))
    private void txmods$addonsAfterVanilla(Frustum frustum, double cameraX, double cameraY, double cameraZ,
            float partialTicks, CallbackInfo ci) {

        if (TxModsConfig.enabled(Tweak.INVISIBLE_PLAYERS))
            txmods$drawInvisiblePlayers(frustum, partialTicks);

        if (TxModsConfig.enabled(Tweak.CROSSHAIR_TARGET_OUTLINE))
            txmods$drawMeleeCrosshairPlayer(frustum, partialTicks);

        if (TxModsConfig.enabled(Tweak.PEARL_PREVIEW))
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

        for (AbstractClientPlayer player : client.level.players()) {
            if (player == client.player)
                continue;

            if (player.isSpectator())
                continue;

            if (!player.isInvisible())
                continue;

            if (!frustum.isVisible(player.getBoundingBox()))
                continue;

            txmods$outlinePlayer(player, partialTicks);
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
        Player target = txmods$meleeCrosshairTarget(Minecraft.getInstance());

        if (target == null)
            return;

        if (!frustum.isVisible(target.getBoundingBox()))
            return;

        txmods$outlinePlayer(target, partialTicks);
    }

    @Unique
    private static void txmods$outlinePlayer(Player player, float partialTicks) {
        Vec3 lerped = player.getPosition(partialTicks);
        Vec3 delta  = lerped.subtract(player.position());

        Gizmos.cuboid(player.getBoundingBox().move(delta), PLAYER_OUTLINE);
    }

    @Unique
    private static Player txmods$meleeCrosshairTarget(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.hitResult == null)
            return null;

        if (mc.gameMode == null)
            return null;

        Player attacker = mc.gameMode.isSpectator() ? SpectatedPlayer.of(mc) : mc.player;

        if (attacker == null)
            return null;

        if (attacker == mc.player && mc.player.isHandsBusy())
            return null;

        if (mc.hitResult.getType() != HitResult.Type.ENTITY)
            return null;

        EntityHitResult entityHit = (EntityHitResult) mc.hitResult;

        if (!(entityHit.getEntity() instanceof Player target))
            return null;

        if (target == mc.player || target == attacker)
            return null;

        ItemStack heldItem = attacker.getItemInHand(InteractionHand.MAIN_HAND);

        if (!heldItem.isItemEnabled(mc.level.enabledFeatures()))
            return null;

        if (attacker.cannotAttackWithItem(heldItem, 0))
            return null;

        if (heldItem.get(DataComponents.PIERCING_WEAPON) != null)
            return null;

        AttackRange customItemRange = heldItem.get(DataComponents.ATTACK_RANGE);

        if (customItemRange != null && !customItemRange.isInRange(attacker, entityHit.getLocation()))
            return null;

        return target;
    }

    @Unique
    private static void txmods$drawPearlLanding(Frustum frustum, float partialTicks) {
        Minecraft mc = Minecraft.getInstance();

        if (!EnderPearlTrajectoryPreview.shouldDraw(mc)) {
            EnderPearlTrajectoryPreview.clearCache();
            return;
        }

        Vec3 landing = EnderPearlTrajectoryPreview.predictLandingPosition(mc.level, mc.player, partialTicks);
        Vec3 anchor  = mc.player.getEyePosition(partialTicks);

        if (!txmods$landingMayBeVisible(frustum, landing, anchor))
            return;

        Vec3 onGround = new Vec3(landing.x, landing.y + 0.02, landing.z);

        Gizmos.circle(onGround, OUTER_RING_RADIUS, OUTER_RING).setAlwaysOnTop();
        Gizmos.circle(onGround, INNER_RING_RADIUS, INNER_RING).setAlwaysOnTop();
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
