package com.teslicek.txmods;

import com.teslicek.txmods.TxModsKeyBindings;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class TxFullbrightClient implements ClientModInitializer {

    private static KeyMapping       toggleKey;
    private static volatile boolean enabled         = true;
    private static volatile boolean refillRequested = false;

    public static boolean isEnabled() {
        return enabled;
    }

    public static boolean consumeRefillRequest() {
        if (!refillRequested)
            return false;

        refillRequested = false;
        return true;
    }

    @Override
    public void onInitializeClient() {
        toggleKey = new KeyMapping("key.txmods.fullbright", GLFW.GLFW_KEY_B, TxModsKeyBindings.CATEGORY);
        KeyMappingHelper.registerKeyMapping(toggleKey);
        ClientTickEvents.END_CLIENT_TICK.register(TxFullbrightClient::onEndClientTick);
    }

    private static void onEndClientTick(Minecraft client) {
        if (toggleKey == null)
            return;

        while (toggleKey.consumeClick()) {
            enabled = !enabled;

            if (enabled)
                refillRequested = true;

            showStatus(client);
        }
    }

    private static void showStatus(Minecraft client) {
        if (client.gui == null)
            return;

        Component message = Component.literal("Fullbright: " + (enabled ? "ON" : "OFF"))
                .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.GRAY);

        client.gui.hud.setOverlayMessage(message, false);
    }
}
