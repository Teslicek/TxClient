package com.teslicek.txmods.enderpearl;

import java.util.function.Predicate;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.EnderpearlItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class EnderPearlTrajectoryPreview {

    private static final int    MAX_SIMULATION_TICKS       = 240;
    private static final double THROWABLE_GRAVITY_PER_TICK = 0.03;
    private static final double DRAG_AIR                   = 0.99;
    private static final double DRAG_WATER                 = 0.8;

    private static Level     cachedLevel;
    private static ItemStack cachedStack;
    private static long      cachedGameTime;
    private static double    cachedX;
    private static double    cachedY;
    private static double    cachedZ;
    private static float     cachedPitch;
    private static float     cachedYaw;
    private static Vec3      cachedLanding;

    private EnderPearlTrajectoryPreview() {
    }

    public static boolean shouldDraw(Minecraft mc) {
        if (mc.level == null || mc.player == null)
            return false;

        if (mc.gui.hud.isHidden())
            return false;

        if (mc.player.isSpectator())
            return false;

        return mc.player.isHolding(Items.ENDER_PEARL);
    }

    public static void clearCache() {
        cachedLevel   = null;
        cachedStack   = null;
        cachedLanding = null;
    }

    public static Vec3 predictLandingPosition(Level level, Player player, float partialTicks) {
        ItemStack stack    = pearlStackHeldBy(player);
        long      gameTime = level.getGameTime();
        double    x        = player.getX();
        double    y        = player.getY();
        double    z        = player.getZ();
        float     pitch    = player.getViewXRot(partialTicks);
        float     yaw      = player.getViewYRot(partialTicks);

        if (level == cachedLevel && stack == cachedStack && gameTime == cachedGameTime && x == cachedX && y == cachedY && z == cachedZ && pitch == cachedPitch && yaw == cachedYaw)
            return cachedLanding;

        cachedLevel    = level;
        cachedStack    = stack;
        cachedGameTime = gameTime;
        cachedX        = x;
        cachedY        = y;
        cachedZ        = z;
        cachedPitch    = pitch;
        cachedYaw      = yaw;
        cachedLanding  = simulateLanding(level, player, stack, pitch, yaw);

        return cachedLanding;
    }

    private static Vec3 simulateLanding(Level level, Player player, ItemStack stack, float pitch, float yaw) {
        ThrownEnderpearl pearl = new ThrownEnderpearl(level, player, stack);

        pearl.shootFromRotation(player, pitch, yaw, 0.0F, EnderpearlItem.PROJECTILE_SHOOT_POWER, 0.0F);

        Vec3                     pos    = pearl.position();
        Vec3                     motion = pearl.getDeltaMovement();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        Predicate<Entity> projectileHitPredicate = target -> {
            if (!target.isPickable() || target.isRemoved() || target == player)
                return false;

            return !(target instanceof Player p) || !p.isSpectator();
        };

        for (int tick = 0; tick < MAX_SIMULATION_TICKS; tick++) {
            motion = motion.add(0.0, -THROWABLE_GRAVITY_PER_TICK, 0.0);

            boolean inWater = level.getFluidState(cursor.set(pos.x, pos.y, pos.z)).is(FluidTags.WATER);
            double  drag    = inWater ? DRAG_WATER : DRAG_AIR;

            motion = motion.scale(drag);

            pearl.setPos(pos);
            pearl.setDeltaMovement(motion);

            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(pearl, projectileHitPredicate);

            if (hit.getType() != HitResult.Type.MISS)
                return hit.getLocation();

            pos = pos.add(motion);
        }

        return pos;
    }

    private static ItemStack pearlStackHeldBy(Player player) {
        ItemStack main = player.getMainHandItem();

        return main.is(Items.ENDER_PEARL) ? main : player.getOffhandItem();
    }
}
