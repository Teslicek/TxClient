package com.teslicek.txmods.antiafk;

import com.mojang.blaze3d.platform.InputConstants;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsClient;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.freecam.Freecam;
import com.teslicek.txmods.mixin.ClientInputAccessor;
import com.teslicek.txmods.mixin.HudTitleAccessor;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;

public final class AntiAfk {

    private static final String TRIGGER = "afk";

    private static final int CYCLE_TICKS = 20;

    private static final int LEAD_TICK = 0;

    private static final int RETURN_TICK = 1;

    private static final float YAW_STEP = 3.0F;

    private static final Input FORWARD_INPUT = new Input(true, false, false, false, false, true, false);

    private static final Input BACKWARD_INPUT = new Input(false, true, false, false, false, true, false);

    private static final Vec2 FORWARD_VECTOR = new Vec2(0.0F, 1.0F);

    private static final Vec2 BACKWARD_VECTOR = new Vec2(0.0F, -1.0F);

    private static KeyMapping toggleKey;

    private static int phase = -1;

    private static boolean leadForward = true;

    private AntiAfk() {
    }

    public static void register() {
        toggleKey = TxModsClient.key("key.txmods.anti_afk", InputConstants.UNKNOWN.getValue());
        ClientTickEvents.START_CLIENT_TICK.register(AntiAfk::onStartClientTick);
        ClientTickEvents.END_CLIENT_TICK.register(AntiAfk::onEndClientTick);
    }

    public static void onSessionEnd() {
        phase = -1;
    }

    public static void applyInput(ClientInputAccessor input) {
        if (Freecam.isActive())
            return;

        float impulse = nudgeImpulse();

        if (impulse == 0.0F)
            return;

        boolean forward = impulse > 0.0F;

        input.txmods$setKeyPresses(forward ? FORWARD_INPUT : BACKWARD_INPUT);
        input.txmods$setMoveVector(forward ? FORWARD_VECTOR : BACKWARD_VECTOR);
    }

    private static void onStartClientTick(Minecraft client) {
        if (!TxModsConfig.antiAfk() || Freecam.isActive() || !isAfkTitleShowing(client)) {
            phase = -1;
            return;
        }

        phase = (phase + 1) % CYCLE_TICKS;

        if (phase == LEAD_TICK)
            leadForward = !leadForward;

        float impulse = nudgeImpulse();

        if (impulse != 0.0F)
            client.player.setYRot(client.player.getYRot() + YAW_STEP * impulse);
    }

    private static void onEndClientTick(Minecraft client) {
        while (toggleKey.consumeClick()) {
            if (!TxModsConfig.enabled(Tweak.ANTI_AFK))
                continue;

            boolean enabled = !TxModsConfig.antiAfk();

            TxModsConfig.setAntiAfk(enabled);
            TxModsClient.overlayToggle(client, "Anti AFK", enabled);

            if (!enabled)
                phase = -1;
        }
    }

    private static float nudgeImpulse() {
        if (phase == LEAD_TICK)
            return leadForward ? 1.0F : -1.0F;

        if (phase == RETURN_TICK)
            return leadForward ? -1.0F : 1.0F;

        return 0.0F;
    }

    private static boolean isAfkTitleShowing(Minecraft client) {
        LocalPlayer player = client.player;

        if (player == null || client.level == null)
            return false;

        HudTitleAccessor titles = (HudTitleAccessor) client.gui.hud;

        if (titles.txmods$getTitleTime() <= 0)
            return false;

        return mentionsAfk(titles.txmods$getTitle()) || mentionsAfk(titles.txmods$getSubtitle());
    }

    private static boolean mentionsAfk(Component text) {
        return text != null && text.getString().toLowerCase(Locale.ROOT).contains(TRIGGER);
    }
}
