package com.teslicek.txmods;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class TxFullbrightClient {

    private static KeyMapping       toggleKey;
    private static volatile boolean refillRequested = false;

    private TxFullbrightClient() {
    }

    public static boolean isEnabled() {
        return TxModsConfig.fullbright();
    }

    public static boolean consumeRefillRequest() {
        if (!refillRequested)
            return false;

        refillRequested = false;
        return true;
    }

    public static void register() {
        if (TxModsConfig.fullbright())
            refillRequested = true;

        toggleKey = TxModsClient.key("key.txmods.fullbright", GLFW.GLFW_KEY_B);
        ClientTickEvents.END_CLIENT_TICK.register(TxFullbrightClient::onEndClientTick);
    }

    private static void onEndClientTick(Minecraft client) {
        if (toggleKey == null)
            return;

        while (toggleKey.consumeClick()) {
            boolean enabled = !TxModsConfig.fullbright();
            TxModsConfig.setFullbright(enabled);

            if (enabled)
                refillRequested = true;

            TxModsClient.overlayToggle(client, "Fullbright", enabled);
        }
    }
}
