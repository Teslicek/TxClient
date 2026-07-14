package com.teslicek.txmods.mixin;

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
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugRenderer.class)
public class DebugRendererTxArmorHudMixin {

    private static final int MELEE_TARGET_ARGB = 0xFFFF0000;

    @Shadow
    @Final
    private List<DebugRenderer.SimpleDebugRenderer> renderers;

    @Inject(method = "emitGizmos", at = @At("HEAD"))
    private void txmods$playerHitboxGizmosHead(Frustum frustum, double cameraX, double cameraY, double cameraZ,
            float partialTicks, CallbackInfo ci) {

        if (!this.renderers.isEmpty())
            return;

        txmods$drawMeleeCrosshairPlayer(frustum, partialTicks);
    }

    @Inject(method = "emitGizmos", at = @At("TAIL"))
    private void txmods$playerHitboxGizmosTail(Frustum frustum, double cameraX, double cameraY, double cameraZ,
            float partialTicks, CallbackInfo ci) {

        if (this.renderers.isEmpty())
            return;

        txmods$drawMeleeCrosshairPlayer(frustum, partialTicks);
    }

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
        Vec3 delta = lerped.subtract(target.position());

        Gizmos.cuboid(target.getBoundingBox().move(delta), GizmoStyle.stroke(MELEE_TARGET_ARGB));
    }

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
        Entity target = entityHit.getEntity();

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
}
