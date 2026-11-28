package com.teslicek.txmods;

import com.teslicek.txmods.antiafk.AntiAfk;
import com.teslicek.txmods.autogg.CubeCraftAutoGG;
import com.teslicek.txmods.blockoutline.BlockOutlines;
import com.teslicek.txmods.freecam.Freecam;
import com.teslicek.txmods.offhandplace.OffhandPlaceClicker;
import com.teslicek.txmods.oreesp.OreESP;
import com.teslicek.txmods.serverlist.PublicServers;
import com.teslicek.txmods.shulkerbox.ShulkerBoxPreview;
import com.teslicek.txmods.shulkerbox.ShulkerBoxPreviewClientTooltipComponent;
import com.teslicek.txmods.ui.TxModsSettingsScreen;
import com.teslicek.txmods.voicechat.VoiceChat;
import com.teslicek.txmods.zoom.ZoomClient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.jspecify.annotations.Nullable;

public final class ClientEvents {

    private static final List<KeyMapping> KEYS = new ArrayList<>();

    private static boolean keysAdded;

    private ClientEvents() {
    }

    public static void registerKey(KeyMapping mapping) {
        if (keysAdded)
            throw new IllegalStateException("Key mapping " + mapping.getName() + " was registered after the options were created");

        KEYS.add(mapping);
    }

    public static void startTick(Minecraft client) {
        ZoomClient.onStartClientTick(client);
        OffhandPlaceClicker.onStartClientTick(client);
        AntiAfk.onStartClientTick(client);
    }

    public static void endTick(Minecraft client) {
        OreESP.onEndClientTick(client);
        BlockOutlines.onEndClientTick(client);
        TxFullbrightClient.onEndClientTick(client);
        CubeCraftAutoGG.onEndClientTick(client);
        ZoomClient.onEndClientTick(client);
        Freecam.onEndClientTick(client);
        TxMinimapHud.onEndClientTick(client);
        AntiAfk.onEndClientTick(client);
        TxModsSettingsScreen.onEndClientTick(client);
        VoiceChat.onEndClientTick(client);
    }

    public static void started(Minecraft client) {
        MinimapHeads.create();

        if (TxModsConfig.enabled(Tweak.PUBLIC_SERVER_LIST))
            PublicServers.preload();
    }

    public static void disconnected(Minecraft client) {
        AntiAfk.onSessionEnd();
        Freecam.onSessionEnd(client);
        OreESP.onSessionEnd();
        ZoomClient.onSessionEnd(client);
        VoiceChat.stop();
    }

    public static void gameMessage(Component message) {
        CubeCraftAutoGG.onGameMessage(message);
    }

    public static @Nullable ClientTooltipComponent tooltip(TooltipComponent data) {
        return data instanceof ShulkerBoxPreview.TooltipData component ? new ShulkerBoxPreviewClientTooltipComponent(component) : null;
    }

    public static KeyMapping[] withKeys(KeyMapping[] vanilla) {
        keysAdded = true;

        List<KeyMapping> merged = new ArrayList<>(List.of(vanilla));

        for (KeyMapping key : KEYS) {
            if (!merged.contains(key))
                merged.add(key);
        }

        return merged.toArray(KeyMapping[]::new);
    }
}
