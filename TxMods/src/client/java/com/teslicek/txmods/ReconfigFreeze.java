package com.teslicek.txmods;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;

public final class ReconfigFreeze {

    public static final long FREEZE_TIMEOUT_MS = 5_000L;

    private static long startMs = 0L;

    private static boolean abandoned = false;

    private ReconfigFreeze() {
    }

    public static boolean shouldFreeze() {
        Minecraft mc = Minecraft.getInstance();
        boolean inReconfig = mc.gui.screen() instanceof ServerReconfigScreen;

        if ((mc.level != null && !inReconfig) || mc.gui.screen() instanceof TitleScreen) {
            startMs = 0L;
            abandoned = false;

            return false;
        }

        if (!inReconfig) {
            if (startMs != 0L)
                abandoned = true;

            return false;
        }

        if (abandoned)
            return false;

        if (mc.gui.overlay() != null) {
            abandoned = true;

            return false;
        }

        long now = System.currentTimeMillis();

        if (startMs == 0L)
            startMs = now;

        return now - startMs < FREEZE_TIMEOUT_MS;
    }
}
