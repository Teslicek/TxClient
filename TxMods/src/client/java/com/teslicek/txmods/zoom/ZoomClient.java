package com.teslicek.txmods.zoom;

import com.mojang.blaze3d.platform.InputConstants;
import com.teslicek.txmods.TxModsClient;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

public final class ZoomClient {

    public static final float ZOOM_HOLD_FOV = 25.5f;
    private static KeyMapping zoomKey;
    private static boolean zoomHeldLastTick;
    private static boolean savedSmoothCamera;
    private static boolean smoothCameraAtTickStart;

    public static void register() {
        zoomKey = TxModsClient.key("key.txmods.zoom", InputConstants.KEY_C);
        ClientTickEvents.START_CLIENT_TICK.register(c -> {
            smoothCameraAtTickStart = c.options.smoothCamera;
        });
        ClientTickEvents.END_CLIENT_TICK.register(ZoomClient::onEndClientTick);
    }

    public static boolean isZoomActive() {
        Minecraft client = Minecraft.getInstance();

        if (zoomKey == null) {
            return false;
        }

        return zoomKey.isDown()
            && client.level != null
            && client.player != null;
    }

    public static void onSessionEnd(Minecraft client) {
        if (!zoomHeldLastTick)
            return;

        client.options.smoothCamera = savedSmoothCamera;
        zoomHeldLastTick            = false;
    }

    private static void onEndClientTick(Minecraft client) {
        if (zoomKey == null) {
            return;
        }

        Options options = client.options;
        boolean held = isZoomActive();

        if (held) {
            if (!zoomHeldLastTick) {
                savedSmoothCamera = smoothCameraAtTickStart;
            }

            options.smoothCamera = true;
            zoomHeldLastTick = true;

            return;
        }

        if (zoomHeldLastTick) {
            options.smoothCamera = savedSmoothCamera;
            zoomHeldLastTick = false;
        }
    }
}
