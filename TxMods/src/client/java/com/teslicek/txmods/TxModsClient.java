package com.teslicek.txmods;

import com.teslicek.txmods.antiafk.AntiAfk;
import com.teslicek.txmods.blockoutline.BlockOutlines;
import com.teslicek.txmods.autogg.CubeCraftAutoGG;
import com.teslicek.txmods.freecam.Freecam;
import com.teslicek.txmods.offhandplace.OffhandPlaceClicker;
import com.teslicek.txmods.oreesp.OreESP;
import com.teslicek.txmods.serverlist.PublicServers;
import com.teslicek.txmods.shulkerbox.ShulkerBoxPreview;
import com.teslicek.txmods.ui.TxModsSettingsScreen;
import com.teslicek.txmods.zoom.ZoomClient;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class TxModsClient implements ClientModInitializer {

    public static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("txmods", "controls"));

    @Override
    public void onInitializeClient() {
        TxModsConfig.load();

        OreESP.register();
        BlockOutlines.register();
        TxFullbrightClient.register();
        ShulkerBoxPreview.register();
        CubeCraftAutoGG.register();
        ZoomClient.register();
        Freecam.register();
        OffhandPlaceClicker.register();
        TxMinimapHud.register();
        AntiAfk.register();
        TxModsSettingsScreen.register();

        ClientEvents.onStarted(client -> {
            if (TxModsConfig.enabled(Tweak.PUBLIC_SERVER_LIST))
                PublicServers.preload();
        });
        ClientEvents.onDisconnect(TxModsClient::onDisconnect);
    }

    public static KeyMapping key(String translationKey, int keyCode) {
        KeyMapping mapping = new KeyMapping(translationKey, keyCode, CATEGORY);
        ClientEvents.registerKey(mapping);
        return mapping;
    }

    public static void overlayToggle(Minecraft client, String name, boolean enabled) {
        if (client.gui == null)
            return;

        Component message = Component.literal(name + ": " + (enabled ? "ON" : "OFF"))
                .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.GRAY);

        client.gui.hud.setOverlayMessage(message, false);
    }

    static boolean isHudVisible(Minecraft mc) {
        return !mc.gui.hud.isHidden() && mc.player != null && mc.level != null;
    }

    private static void onDisconnect(Minecraft client) {
        AntiAfk.onSessionEnd();
        Freecam.onSessionEnd(client);
        OreESP.onSessionEnd();
        ZoomClient.onSessionEnd(client);
    }
}
