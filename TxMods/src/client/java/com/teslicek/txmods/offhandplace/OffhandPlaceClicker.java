package com.teslicek.txmods.offhandplace;

import com.mojang.blaze3d.platform.InputConstants;
import com.teslicek.txmods.TxModsClient;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.freecam.Freecam;
import com.teslicek.txmods.mixin.MinecraftRightClickDelayAccessor;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;

public final class OffhandPlaceClicker {

    private static KeyMapping configKey;
    private static boolean    wasActive = false;
    private static long       nextClickAtNanos;

    public static void onConfigChanged() {
        wasActive = false;
    }

    public static void register() {
        configKey = TxModsClient.key("key.txmods.offhand_place_clicker", InputConstants.UNKNOWN.getValue());
        ClientTickEvents.START_CLIENT_TICK.register(OffhandPlaceClicker::onStartClientTick);
        ClientTickEvents.END_CLIENT_TICK.register(OffhandPlaceClicker::onEndClientTick);
    }

    private static void onEndClientTick(Minecraft client) {
        if (configKey == null)
            return;

        while (configKey.consumeClick())
            OffhandPlaceClickerDialog.open(client.gui.screen());
    }

    private static void onStartClientTick(Minecraft client) {
        if (!shouldDriveClicks(client)) {
            wasActive = false;
            return;
        }

        MinecraftRightClickDelayAccessor delay = (MinecraftRightClickDelayAccessor) (Object) client;
        long now = System.nanoTime();

        if (!wasActive) {
            wasActive = true;
            scheduleNext(now);
            delay.txmods$setRightClickDelay(100);
            return;
        }

        if (now >= nextClickAtNanos) {
            delay.txmods$setRightClickDelay(0);
            scheduleNext(now);
            return;
        }

        delay.txmods$setRightClickDelay(100);
    }

    private static boolean shouldDriveClicks(Minecraft client) {
        if (!TxModsConfig.offhandPlaceClickerEnabled())
            return false;

        if (Freecam.isActive())
            return false;

        if (client.player == null || client.level == null)
            return false;

        if (client.gui.screen() != null)
            return false;

        if (!client.mouseHandler.isMouseGrabbed())
            return false;

        if (client.player.isSpectator() || client.player.isUsingItem())
            return false;

        if (!client.options.keyUse.isDown())
            return false;

        return hasSolidBlockInOffhand(client.player.getOffhandItem());
    }

    private static boolean hasSolidBlockInOffhand(ItemStack offhand) {
        if (offhand.isEmpty())
            return false;

        if (!(offhand.getItem() instanceof BlockItem blockItem))
            return false;

        BlockState state = blockItem.getBlock().defaultBlockState();
        return state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    private static void scheduleNext(long nowNanos) {
        int minCps = TxModsConfig.offhandPlaceClickerMinCps();
        int maxCps = TxModsConfig.offhandPlaceClickerMaxCps();
        int cps = minCps + ThreadLocalRandom.current().nextInt((maxCps - minCps) + 1);
        nextClickAtNanos = nowNanos + 1_000_000_000L / cps;
    }
}
