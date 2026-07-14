package com.teslicek.txmods;

import com.teslicek.txmods.freecam.Freecam;
import com.teslicek.txmods.oreesp.OreESP;
import com.teslicek.txmods.zoom.ZoomClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientLoginConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;

public final class ClientSessionCleanup implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ClientPlayConnectionEvents.DISCONNECT.register(ClientSessionCleanup::onDisconnect);
        ClientConfigurationConnectionEvents.DISCONNECT.register(ClientSessionCleanup::onDisconnect);
        ClientLoginConnectionEvents.DISCONNECT.register(ClientSessionCleanup::onDisconnect);
    }

    private static void onDisconnect(Object handler, Minecraft client) {
        Freecam.onSessionEnd(client);
        OreESP.onSessionEnd();
        ZoomClient.onSessionEnd(client);
    }
}
