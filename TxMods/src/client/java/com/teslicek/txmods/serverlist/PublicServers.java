package com.teslicek.txmods.serverlist;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.util.Util;

public final class PublicServers {

    private static final String RESOURCE = "/assets/txmods/public_servers.json";
    private static final String FILE     = "servers_public.dat";

    private static CompletableFuture<PublicServerList> list;
    private static boolean                             showingAll;
    private static String                              query = "";

    private PublicServers() {
    }

    public static void preload() {
        if (list != null)
            return;

        Minecraft minecraft = Minecraft.getInstance();

        list = CompletableFuture.supplyAsync(() -> open(minecraft), Util.ioPool());
    }

    public static PublicServerList list() {
        if (list == null)
            throw new IllegalStateException("Public server list was never preloaded");

        return list.join();
    }

    public static boolean isShowingAll() {
        return showingAll;
    }

    public static void setShowingAll(boolean showAll) {
        showingAll = showAll;
    }

    public static boolean isFiltering() {
        return showingAll && !query.isBlank();
    }

    public static String query() {
        return query;
    }

    public static void setQuery(String value) {
        query = value;
    }

    public static void flush() {
        if (list == null || !list.isDone())
            return;

        list.join().flush();
    }

    public static void resetPings(ServerList servers) {
        for (int index = 0; index < servers.size(); index ++)
            servers.get(index).setState(ServerData.State.INITIAL);
    }

    public static ServerList matching(ServerList servers) {
        String needle = query.strip().toLowerCase(Locale.ROOT);

        if (needle.isEmpty())
            return servers;

        ServerList matches = new ServerList(Minecraft.getInstance());

        for (int index = 0; index < servers.size(); index ++) {
            ServerData server = servers.get(index);

            if (server.name.toLowerCase(Locale.ROOT).contains(needle) || server.ip.toLowerCase(Locale.ROOT).contains(needle))
                matches.add(server, false);
        }

        return matches;
    }

    private static PublicServerList open(Minecraft minecraft) {
        PublicServerList servers = new PublicServerList(minecraft, minecraft.gameDirectory.toPath().resolve(FILE));

        if (servers.exists()) {
            servers.load();
            return servers;
        }

        seed(servers);
        servers.save();
        servers.flush();

        return servers;
    }

    private static void seed(PublicServerList servers) {
        try (InputStream stream = PublicServers.class.getResourceAsStream(RESOURCE)) {
            if (stream == null)
                throw new IllegalStateException("TxMods public server list is missing: " + RESOURCE);

            JsonArray entries = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonArray();

            for (JsonElement entry : entries) {
                JsonArray pair = entry.getAsJsonArray();

                if (pair.size() != 2)
                    throw new IllegalStateException("TxMods public server entry is not [name, address]: " + entry);

                servers.add(new ServerData(pair.get(0).getAsString(), pair.get(1).getAsString(), ServerData.Type.OTHER), false);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to read TxMods public server list " + RESOURCE, exception);
        }
    }
}
