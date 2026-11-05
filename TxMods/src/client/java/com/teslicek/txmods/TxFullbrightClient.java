package com.teslicek.txmods;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class TxFullbrightClient {

    private static KeyMapping toggleKey;
    private static boolean    refillRequested = false;

    private TxFullbrightClient() {
    }

    public static boolean consumeRefillRequest() {
        if (!refillRequested)
            return false;

        refillRequested = false;
        return true;
    }

    public static void requestRefill() {
        refillRequested = true;
    }

    public static void register() {
        if (TxModsConfig.fullbright())
            refillRequested = true;

        toggleKey = TxModsClient.key("key.txmods.fullbright", InputConstants.KEY_B);
        ClientEvents.onEndTick(TxFullbrightClient::onEndClientTick);
    }

    private static void onEndClientTick(Minecraft client) {
        while (toggleKey.consumeClick()) {
            if (!TxModsConfig.enabled(Tweak.FULLBRIGHT))
                continue;

            boolean enabled = !TxModsConfig.fullbright();
            TxModsConfig.setFullbright(enabled);

            if (enabled)
                refillRequested = true;

            TxModsClient.overlayToggle(client, "Fullbright", enabled);
        }
    }
}
