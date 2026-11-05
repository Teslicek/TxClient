package com.teslicek.txmods.autogg;

import com.teslicek.txmods.ClientEvents;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

public final class CubeCraftAutoGG {

    private static final String TRIGGER         = "Play Again \u2022 Map Selection \u2022 Leave";
    private static final String GG_MESSAGE      = "gg";
    private static final long   COOLDOWN_MILLIS = 5_000L;
    private static final long   SEND_DELAY_MS   = 125L;

    private static long lastSentAtMillis;
    private static long sendAtMillis = -1L;

    private CubeCraftAutoGG() {
    }

    public static void register() {
        ClientEvents.onGameMessage((Component message, boolean overlay) -> {
            if (!TxModsConfig.enabled(Tweak.AUTO_GG))
                return;

            if (overlay)
                return;

            if (sendAtMillis > 0)
                return;

            String text = message.getString();

            if (text.isEmpty())
                return;

            if (!text.contains(TRIGGER))
                return;

            long now = System.currentTimeMillis();

            if (now - lastSentAtMillis < COOLDOWN_MILLIS)
                return;

            sendAtMillis = now + SEND_DELAY_MS;
        });

        ClientEvents.onEndTick(CubeCraftAutoGG::onEndClientTick);
    }

    private static void onEndClientTick(Minecraft client) {
        if (sendAtMillis < 0)
            return;

        if (System.currentTimeMillis() < sendAtMillis)
            return;

        sendAtMillis = -1L;

        LocalPlayer player = client.player;

        if (player == null)
            return;

        player.connection.sendChat(GG_MESSAGE);
        lastSentAtMillis = System.currentTimeMillis();
    }
}
