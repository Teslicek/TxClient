package com.teslicek.txmods;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

public final class SpectatedPlayer {

    private SpectatedPlayer() {
    }

    public static Player of(Minecraft mc) {
        if (mc.player == null || mc.gameMode == null || !mc.gameMode.isSpectator())
            return null;

        if (mc.getCameraEntity() instanceof Player spectated && spectated != mc.player)
            return spectated;

        return null;
    }
}
