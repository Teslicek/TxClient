package com.teslicek.txmods.zoom;

import com.teslicek.txmods.TxModsKeyBindings;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.lwjgl.glfw.GLFW;

public class ZoomClient implements ClientModInitializer {

    public static final float ZOOM_HOLD_FOV = 25.5f;
    private static KeyMapping zoomKey;
    private static boolean zoomHeldLastTick;
    private static boolean savedSmoothCamera;
    private static boolean smoothCameraAtTickStart;

    @Override
    public void onInitializeClient() {
        zoomKey = new KeyMapping("key.txmods.zoom", GLFW.GLFW_KEY_C, TxModsKeyBindings.CATEGORY);
        KeyMappingHelper.registerKeyMapping(zoomKey);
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
